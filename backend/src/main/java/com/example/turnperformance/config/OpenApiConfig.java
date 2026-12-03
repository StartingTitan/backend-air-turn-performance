package com.example.turnperformance.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;

/**
 * The API-level part of the OpenAPI definition.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Aircraft Turn Performance API",
                version = "0.0.1",
                summary = "Turn performance against airport SLAs, calculated from aircraft-turn events.",
                description = """
                        Serves the aircraft-turn performance dashboard.

                        A **turn** runs from the aircraft's completed `aircraftArrival` to its completed \
                        `aircraftDeparture`. Between those milestones are four timed operations: unloading, \
                        cleaning, loading and departure preparation.

                        **Calculation rules**

                        - All dates and times are airport-local and carry no timezone or UTC offset.
                        - A turn belongs to the local calendar date of its arrival, even if it departs after midnight.
                        - `from` and `to` form an inclusive range of local dates.
                        - `metSla` is `true` when `totalTurnMinutes` is less than or equal to `slaTargetMinutes`. \
                        The comparison uses exact seconds.
                        - `averageTurnMinutes` is the arithmetic mean of the turns in the result. \
                        `slaCompliancePercentage` is `turnsMeetingSla / turnCount × 100`.

                        **Errors** are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details.
                        """),
        servers = @Server(url = "http://localhost:8080", description = "Local development"),
        tags = @Tag(name = OpenApiConfig.AIRPORTS_TAG, description = "SLA definitions and turn performance by airport."))
public class OpenApiConfig {

    public static final String AIRPORTS_TAG = "Airports";
}
