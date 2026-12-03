package com.example.turnperformance.model.response;

import com.example.turnperformance.model.ApiSchemas;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Response for {@code GET /api/airports/{airportCode}/performance}: the summary fields plus every turn. */
@Schema(description = "One airport's performance and every complete turn in the range.", accessMode = READ_ONLY)
public record AirportPerformance(
        @Schema(requiredMode = REQUIRED, pattern = ApiSchemas.AIRPORT_CODE_PATTERN, example = "LGW")
        String airportCode,
        @Schema(requiredMode = REQUIRED, example = "2026-08-03")
        LocalDate from,
        @Schema(requiredMode = REQUIRED, example = "2026-08-09")
        LocalDate to,
        @JsonUnwrapped PerformanceStats stats,
        @Schema(requiredMode = REQUIRED, description = "In date order.")
        List<DailyPerformance> dailyPerformance,
        @Schema(requiredMode = REQUIRED, description = "Every complete turn in the range, ordered by arrival.")
        List<TurnDetail> turns) {
}
