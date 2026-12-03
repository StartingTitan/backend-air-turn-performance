package com.example.turnperformance.model.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Response for {@code GET /api/airports/performance}. */
@Schema(description = "Performance for each airport with turns in the range.", accessMode = READ_ONLY)
public record NetworkPerformance(
        @Schema(requiredMode = REQUIRED, example = "2026-08-03")
        LocalDate from,
        @Schema(requiredMode = REQUIRED, example = "2026-08-09")
        LocalDate to,
        @Schema(requiredMode = REQUIRED, description = "In SLA definition order. Airports without turns are left out.")
        List<AirportSummary> airports) {
}
