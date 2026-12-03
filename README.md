# Aircraft Turn Performance Dashboard

A Spring Boot backend for the supplied React dashboard. It rebuilds aircraft turns from a raw, messy event feed, measures each turn against its airport's SLA, and serves the three endpoints the dashboard calls.

The exercise brief is in [ASSIGNMENT.md](ASSIGNMENT.md). The detailed design notes for the backend are in [backend/README.md](backend/README.md).

## Quickstart

**You need:** JDK 21 or later, and Node.js 22 or later. On macOS: `brew install openjdk@21 node`. On Windows or Linux, use the installers from [Adoptium](https://adoptium.net/) and [Node.js](https://nodejs.org/), or your package manager. Maven doesn't need to be installed: the backend includes the Maven wrapper, which downloads the right version the first time it runs.

**1. Start the backend** on <http://localhost:8080>:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, run `mvnw spring-boot:run` instead.

**2. Point the dashboard at the backend.** From the repository root, copy the example settings:

```bash
cp .env.example .env.local
```

On Windows, use `copy .env.example .env.local` instead. Then set these two lines in `.env.local`:

```dotenv
VITE_USE_MOCK_API=false
VITE_API_BASE_URL=http://localhost:8080
```

**3. Start the dashboard** in a second terminal, from the repository root:

```bash
npm install
npm run dev
```

Open <http://localhost:5173>. It opens on 3–9 August 2026, the week the supplied data covers.

**Explore the API:** Swagger UI is at <http://localhost:8080/swagger-ui.html>. The OpenAPI 3.1 definition is generated from the code and served at <http://localhost:8080/v3/api-docs>, with a copy in [backend/openapi.yaml](backend/openapi.yaml).

**Check it's running:** <http://localhost:8080/actuator/health> reports `"status": "UP"` once the data has loaded.

**Run the tests:**

```bash
cd backend
./mvnw test
```

```bash
npm test
npm run lint
npm run build
```

The backend has 43 tests. The supplied frontend tests assume demo mode, so run them without `.env.local`, or with `VITE_USE_MOCK_API=true`.

## Architecture

### How the backend works

The backend works in two stages. It reads both data files once at startup, rebuilds the turns, and keeps them in memory. Each request then selects the turns it needs from memory and calculates its figures, so requests never touch the files.

```mermaid
flowchart TB
    subgraph Startup["① Once, at startup"]
        direction LR
        Files[("Event feed<br/>and SLA table")] --> Clean["Validate events,<br/>drop duplicates"]
        Clean --> Rebuild["Rebuild turns:<br/>arrival → departure"]
        Rebuild --> Memory[("Complete turns<br/>and SLAs, in memory")]
    end

    subgraph Request["② On every request from the dashboard"]
        direction LR
        Call["GET /api/airports/…"] --> Check{"Known airport,<br/>valid dates?"}
        Check -- yes --> Select["Select turns by<br/>airport and arrival date"]
        Select --> Compare["Compare each turn<br/>with its SLA"]
        Compare --> Figures["JSON: averages, compliance,<br/>daily breakdown"]
        Check -- no --> Problem["JSON: 400 or 404<br/>problem detail"]
    end

    Startup -- "every request reads the turns and SLAs in memory" --> Request
```

### Components

The same flow, by class, and how it connects to the dashboard:

```mermaid
flowchart TB
    subgraph Browser
        UI["React dashboard<br/>Vite, port 5173"]
    end

    subgraph Backend["Spring Boot backend, port 8080"]
        direction TB
        Controller["AirportController<br/>REST, problem-detail errors"]
        Service["PerformanceService<br/>stats, daily breakdown, turn detail"]
        Turns["TurnRepository<br/>turns in memory"]
        Slas["SlaRepository<br/>SLAs in memory"]
        Assembler["TurnAssembler<br/>events → turns"]
        EventSource["JsonFileTurnEventSource<br/>implements TurnEventSource"]
        SlaSource["MarkdownSlaSource<br/>implements SlaSource"]

        Controller --> Service
        Service --> Turns
        Service --> Slas
        Turns -- at startup --> Assembler
        Assembler --> EventSource
        Slas -- at startup --> SlaSource
    end

    Events[("data/turn-events.json")]
    SlaFile[("data/airport-slas.md")]

    UI -- "GET /api/airports/…" --> Controller
    EventSource --> Events
    SlaSource --> SlaFile
```

### Turn assembly

The event file stands in for a remote stream, so assembly assumes nothing about order or uniqueness:

```mermaid
flowchart TD
    Raw["1,415 raw events"] --> Parse{"Valid against<br/>the event contract?"}
    Parse -- no --> Rejected["Rejected and logged<br/>(INVALID_EVENT)"]
    Parse -- yes --> Dedupe{"eventId<br/>seen before?"}
    Dedupe -- yes --> Dropped["Dropped and counted<br/>(15 duplicates)"]
    Dedupe -- no --> Group["Group by airport + flight number"]
    Group --> Replay["Replay each group in time order:<br/>arrival opens a turn, departure closes it"]
    Replay --> Complete{"Has both arrival<br/>and departure?"}
    Complete -- no --> Excluded["Excluded and logged<br/>(INCOMPLETE_TURN)"]
    Complete -- yes --> Turn["140 complete turns,<br/>with each operation's duration"]
```

## Design notes

These are the choices that most affect the numbers. [backend/README.md](backend/README.md) explains each one, plus the package structure, the design principles and the tests.

- **Java 21 and Spring Boot.** Spring is one of the stacks the team already uses. Records keep the domain and response types short, and Spring's problem-detail support gives standard error responses with little code.
- **Treat the feed as an untrusted stream.** Events are de-duplicated by `eventId`, grouped by airport and flight number, and replayed in time order. A turn is identified by the arrival that opened it, not by the date of each event. That handles flight numbers being reused on other days, and keeps a turn that crosses midnight whole.
- **Reject bad data one event at a time.** A malformed event is dropped, counted and logged; it doesn't fail the whole load. A missing or unreadable data file does stop startup, because serving partial figures would be worse.
- **Count only complete turns.** Total turn time needs both an arrival and a departure. An operation missing its STARTED or COMPLETED event is left out of that turn's breakdown, but the turn is kept.
- **Calculate exactly; round only the output.** Durations are compared in seconds, so a 40 min 30 s turn misses a 40-minute SLA. Minutes and percentages are rounded half up to one decimal place only in the response.
- **Keep times airport-local.** No timezone conversion is done, because the contract says local time is authoritative. A turn belongs to the local date of its arrival.
- **Keep it in memory.** The data is small and static, so there's no database. Each repository depends on a source interface, so a stream or a database could replace either file without changing the calculations.
- **Prove the figures independently.** The end-to-end tests check the figures against values calculated separately from the raw file, for example LTN at 35.1 minutes average and 46.4% compliance.

## What I'd improve with more time

- **Implement Security.** Require sign-in with Spring Security, validating tokens from easyJet's identity provider (OAuth2/JWT). Add rate limiting, serve over HTTPS only, and in production turn off Swagger UI and `/v3/api-docs` and restrict CORS to the dashboard's origin.
- **Add Monitoring.** Add Prometheus (request counts, latency, error rates) and use structured JSON logs so problems can be traced.
- **Add Caching.** Cache performance results by airport and date range, since the same week is requested repeatedly and the data only changes when new events arrive.
- **Implement LLM.** Implement a feature where backend works out the figures as it does now, then an LLM only describes them. For example: "LTN missed its SLA on 54% of turns; cleaning ran longest on 6 August." The model never does the maths, so the numbers stay correct.
- **Use Kafka streams.** Replace the startup load with incremental assembly from a Kafka message stream. Store open turns and seen event IDs, so de-duplication and late events survive a restart.
- **Add continuous integration.** Run the backend and frontend checks on Linux, macOS and Windows for every push.
- **Start everything with one command.** Add a Docker Compose file, or serve the built dashboard from the backend, so it runs from a single command on a single origin.
- **Add a production profile.** Turn off Swagger UI and springdoc's generated `/v3/api-docs`, and restrict CORS to the deployed dashboard's origin.

## How I used AI

I used Claude Code as a pair-programming assistant. Claude's API design was too complicated and it was designing the API in a way that I am not familiar with, so I steered it to a simple Controller → Service → Repository flow. This is the flow that most APIs use, which is a production-ready style. This also keeps each layer easy to test on its own. I used Claude to check the calculations. It helped me calculate the expected figures from the event file, such as turn counts, averages and SLA compliance per airport. I also checked the endpoint responses myself using Postman. Some of its naming conventions and code structure didn't make sense to me. I renamed and reorganised them so the project and code are cleaner. I also added error handling with Claude. It helped me with cross-checking too. I had to change and validate the designs myself so it is not over-engineered and the structure makes sense. I had to review every change and check results.

