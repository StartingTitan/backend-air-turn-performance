package com.example.turnperformance.controller;

import com.example.turnperformance.config.OpenApiConfig;
import com.example.turnperformance.model.AirportSla;
import com.example.turnperformance.model.DateRange;
import com.example.turnperformance.model.response.AirportPerformance;
import com.example.turnperformance.model.response.NetworkPerformance;
import com.example.turnperformance.repository.SlaRepository;
import com.example.turnperformance.service.PerformanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

/**
 * The three endpoints the dashboard calls.
 * {@link ApiExceptionHandler}.
 */
@RestController
@RequestMapping("/api/airports")
@Tag(name = OpenApiConfig.AIRPORTS_TAG)
public class AirportController {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String FROM_DESCRIPTION = "First local date of the range, inclusive.";
    private static final String TO_DESCRIPTION = "Last local date of the range, inclusive. Must not be before `from`.";
    private static final String INVALID_DATES = "`from` or `to` is missing or is not a valid `YYYY-MM-DD` date, "
            + "or `from` is after `to`.";
    private static final String INVALID_DATES_EXAMPLE = """
            {"title": "Invalid date range", "status": 400, "detail": "from (2026-08-09) must not be after to (2026-08-03)"}""";

    private final SlaRepository slas;
    private final PerformanceService performance;

    public AirportController(SlaRepository slas, PerformanceService performance) {
        this.slas = slas;
        this.performance = performance;
    }

    @GetMapping("/slas")
    @Operation(
            operationId = "getAirportSlas",
            summary = "List airport SLAs",
            description = "Returns the SLA definition for each of the five airports, in definition order.")
    @ApiResponse(responseCode = "200", description = "The SLA definitions.")
    public List<AirportSla> slas() {
        return slas.all();
    }

    @GetMapping("/performance")
    @Operation(
            operationId = "getNetworkPerformance",
            summary = "Compare performance across airports",
            description = "Returns one summary for each airport that has turns in the range, in SLA definition "
                    + "order. Airports with no turns in the range are left out.")
    @ApiResponse(responseCode = "200", description = "Performance for each airport with turns in the range.")
    @ApiResponse(responseCode = "400", description = INVALID_DATES, content = @Content(
            mediaType = PROBLEM_JSON,
            schema = @Schema(implementation = ProblemDetail.class),
            examples = @ExampleObject(value = INVALID_DATES_EXAMPLE)))
    public NetworkPerformance network(
            @Parameter(description = FROM_DESCRIPTION, example = "2026-08-03")
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate from,
            @Parameter(description = TO_DESCRIPTION, example = "2026-08-09")
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate to) {
        return performance.network(new DateRange(from, to));
    }

    @GetMapping("/{airportCode}/performance")
    @Operation(
            operationId = "getAirportPerformance",
            summary = "Get one airport's performance and turns",
            description = "Returns the airport's summary fields and every complete turn in the range, ordered by "
                    + "arrival, with its operation durations.")
    @ApiResponse(responseCode = "200", description = "The airport's performance and its turns.")
    @ApiResponse(responseCode = "400", description = INVALID_DATES, content = @Content(
            mediaType = PROBLEM_JSON,
            schema = @Schema(implementation = ProblemDetail.class),
            examples = @ExampleObject(value = INVALID_DATES_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No SLA is defined for the airport.", content = @Content(
            mediaType = PROBLEM_JSON,
            schema = @Schema(implementation = ProblemDetail.class),
            examples = @ExampleObject(value = """
                    {"title": "Unknown airport", "status": 404, "detail": "No SLA is defined for airport 'XYZ'"}""")))
    public AirportPerformance airport(
            @Parameter(
                    description = "A three-letter airport code with an SLA definition. Case-sensitive.",
                    schema = @Schema(pattern = "^[A-Z]{3}$", example = "LGW"))
            @PathVariable String airportCode,
            @Parameter(description = FROM_DESCRIPTION, example = "2026-08-03")
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate from,
            @Parameter(description = TO_DESCRIPTION, example = "2026-08-09")
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate to) {
        return performance.airport(airportCode, new DateRange(from, to));
    }
}
