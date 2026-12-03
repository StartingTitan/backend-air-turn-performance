# Turn performance backend

This is a Spring Boot 4 service (Java 21, Maven) that turns the raw aircraft turn-event feed into SLA performance figures for the dashboard. At startup it validates the events, rebuilds each turn from arrival to departure, then serves the three endpoints in [`docs/api-contract.md`](../docs/api-contract.md) from that data.

## Run

Requires JDK 21. Maven doesn't need to be installed: `./mvnw` (macOS and Linux) and `mvnw.cmd` (Windows) are the Maven wrapper, which downloads Maven 3.10.2 the first time it runs.

```bash
./mvnw spring-boot:run   # http://localhost:8080
./mvnw test              # unit and end-to-end API tests
./mvnw package           # self-contained jar in target/
```

**Health check:** <http://localhost:8080/actuator/health> reports `"status": "UP"`, and `/actuator/health/liveness` and `/actuator/health/readiness` are there for container probes.

To run it with the dashboard, follow the [Quickstart](../README.md#quickstart) in the root README.

## API definition

The OpenAPI definition is generated from the code by springdoc, so the code is the only definition to maintain and the two can't drift apart. With the backend running, open **Swagger UI** at <http://localhost:8080/swagger-ui.html> to browse the endpoints and try them out. The raw definition is at <http://localhost:8080/v3/api-docs> (add `.yaml` for YAML), so you can import that URL into Postman or Insomnia.

The annotations live where each part of the API is defined:

| Where | Annotations | What they describe |
| --- | --- | --- |
| `config/OpenApiConfig` | `@OpenAPIDefinition`, `@Info`, `@Server`, `@Tag` | The title, version, calculation rules, the local server and the `Airports` tag. |
| `controller/AirportController` | `@Tag`, `@Operation`, `@Parameter`, `@ApiResponse` | Each endpoint's summary, its parameters with examples, and its 200, 400 and 404 responses with problem-detail examples. |
| `controller/ApiExceptionHandler` | `@ApiResponse`, `@ResponseStatus` | The 500 response. springdoc adds it to every endpoint, so it is written once. |
| `model`, `model.response` | `@Schema` | Field descriptions, examples, patterns and required fields. Response models are `readOnly`, because the API only returns them. Shared wording is in `model/ApiSchemas`. |

## How it works

```mermaid
flowchart LR
    Events[("data/turn-events.json")] --> EventSource["JsonFileTurnEventSource"]
    EventSource --> Assembler["TurnAssembler"]
    Assembler --> Turns["TurnRepository"]
    SlaFile[("data/airport-slas.md")] --> SlaSource["MarkdownSlaSource"]
    SlaSource --> Slas["SlaRepository"]
    Turns --> Service["PerformanceService"]
    Slas --> Service
    Service --> Controller["AirportController"]
```

The [root README](../README.md#architecture) shows how this fits with the dashboard, and how turns are assembled.

The request path follows the usual three layers, one package each: `controller` → `service` → `repository`.

| Package | Responsibility |
| --- | --- |
| `controller` | Controller layer: the REST controller and the error handling. |
| `service` | Service layer: `PerformanceService` calculates the summaries, daily breakdowns and turn details, and reports an unknown airport. |
| `repository` | Repository layer: `TurnRepository` finds turns by airport and date range, and `SlaRepository` looks up SLAs. Both hold their data in memory. |
| `ingest` | The data sources: reads and validates the feed, assembles turns and parses the SLA table. It runs once at startup. |
| `model` | The domain model: `Turn`, `Operation`, `TurnEvent`, `AirportSla`, `DateRange`, and the lifecycle enums. |
| `model.response` | The response records the API returns, such as `AirportPerformance` and `TurnDetail`, and the rounding applied to their figures. |
| `config` | Typed properties (data locations and CORS origins) and the CORS mapping. |

### Key decisions

- **The data is read from `data/`, unmodified.** Maven packages `../data` onto the classpath at build time, so nothing is copied by hand and the app runs from any working directory. To read another export without rebuilding, set `turn-performance.events-location` or `turn-performance.slas-location` to a `file:` URL.
- **The feed is treated as a stream, not a clean table.** `TurnEventSource` is an interface, so a remote stream could replace the JSON file. Assembly makes no assumptions about order or uniqueness:
  - Events are **de-duplicated by `eventId`**. The supplied file has 15 redelivered duplicates. Without this, nothing would break visibly, but repeated events could double-count.
  - Events are grouped by **airport and flight number**, then **replayed in time order**. Each arrival opens a turn and its departure closes it. A turn is therefore identified by the arrival that opened it, not by the calendar date of each event. This handles flight numbers being reused on later dates and keeps a turn that crosses midnight whole.
  - Each malformed event (unknown type, invalid state such as a `STARTED` arrival, a timestamp with an offset, a lowercase airport code) is **rejected on its own** rather than failing the whole load.
  - **Only complete turns count.** Total turn time needs both the arrival and the departure, so a turn missing either is excluded. An operation missing its STARTED or COMPLETED event, or completing before it starts, is left out of that turn's breakdown, but the turn itself is kept.
  - Everything that was dropped is counted in an `IngestReport` and logged at startup, so data-quality problems are visible instead of silently changing the numbers. On the supplied file it reports 140 turns from 1,415 events, with 15 duplicates dropped.
- **Times stay airport-local.** `LocalDateTime` is used throughout, with no timezone conversion, because the contract says local time is authoritative. A turn belongs to the local date of its arrival.
- **Calculations are exact and only the output is rounded.** Durations are measured in seconds, so `metSla` compares the exact duration with the target and a 40 min 30 s turn misses a 40-minute SLA. Minutes, averages and percentages are rounded to one decimal place (half up) only in the response.
- **Empty ranges return zeros.** The network endpoint lists only airports with turns in the range. The airport endpoint returns zero counts and empty lists. `dailyPerformance` contains only days that have turns.
- **Errors use conventional status codes, as RFC 9457 problem details.** A missing or malformed `from` or `to`, an impossible date, or `from` after `to` returns `400`. An airport without an SLA returns `404`, and airport codes are case-sensitive.
- **Errors are handled simply, with try/catch.**
  - *A bad data file stops startup.* If the events or SLA file is missing, is not valid JSON or has no SLA table, the source catches the error, logs a message naming the file (one shared helper, `DataFiles`, so both report it the same way), and stops startup. Serving empty or partial figures would be worse than not starting.
  - *Bad individual events don't stop startup.* They are rejected one at a time and counted in the `IngestReport`, as described above.
  - *Request errors are problem details.* Client errors (400, 404, 405) are described in the response and not logged, because they are expected. Anything unexpected returns a generic 500 problem detail, so internal details are not exposed, and is logged at `ERROR` with the method, path and stack trace.
  - *Startup logs show what was loaded:* the files read, the number of SLAs, events and turns, each dropped event, and a warning if no turns were assembled.
- **Data is held in memory.** The input is a small, static file, so it is assembled once at startup and every request filters an immutable list. A real stream would need incremental assembly and persistent storage. The domain and calculation code would not change.

## Tests

| Test | Covers |
| --- | --- |
| `TurnAssemblerTest` | Shuffled input, duplicate and conflicting event IDs, reused flight numbers, turns across midnight, missing milestones and operations, orphan and invalid events. |
| `SlaDefinitionParserTest` | Reading the Markdown table and rejecting empty or duplicated definitions. |
| `PerformanceServiceTest` | The SLA boundary (exactly on target meets it, seconds over misses it), rounding, inclusive date range edges, daily grouping by arrival date and empty ranges. |
| `DataLoadingTest` | Missing, malformed and empty data files stop startup with a message naming the file. |
| `ApiExceptionHandlerTest` | An unexpected error becomes a 500 problem detail that does not reveal the internal message. |
| `AirportApiTest` | The full application against the supplied data: response shapes, figures checked independently against the raw file, 400 and 404 responses, CORS, that Swagger UI is served and the OpenAPI definition is generated from the annotations, and that the health check reports UP. |

## How I used AI

I used Claude Code as a pair-programming assistant. Claude's API design was too complicated and it was designing the API in a way that I am not familiar with, so I steered it to a simple Controller → Service → Repository flow. This is the flow that most APIs use, which is a production-ready style. This also keeps each layer easy to test on its own. I used Claude to check the calculations. It helped me calculate the expected figures from the event file, such as turn counts, averages and SLA compliance per airport. I also checked the endpoint responses myself using Postman. Some of its naming conventions and code structure didn't make sense to me. I renamed and reorganised them so the project and code are cleaner. I also added error handling with Claude. It helped me with cross-checking too. I had to change and validate the designs myself so it is not over-engineered and the structure makes sense. I had to review every change and check results.
