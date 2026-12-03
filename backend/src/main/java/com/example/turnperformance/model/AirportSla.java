package com.example.turnperformance.model;

import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The maximum total turn time allowed at an airport. Serialised as-is for {@code GET /api/airports/slas}. */
@Schema(description = "The turn-time SLA for one airport.", accessMode = READ_ONLY)
public record AirportSla(
        @Schema(requiredMode = REQUIRED, pattern = ApiSchemas.AIRPORT_CODE_PATTERN, example = "LGW")
        String airportCode,
        @Schema(requiredMode = REQUIRED, minimum = "1", example = "40",
                description = "The maximum total turn time that meets the SLA.")
        int targetTurnMinutes) {
}
