package com.example.turnperformance.model.response;

import com.example.turnperformance.model.ApiSchemas;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** One airport in {@code GET /api/airports/performance}. */
@Schema(description = "One airport's performance in the range.", accessMode = READ_ONLY)
public record AirportSummary(
        @Schema(requiredMode = REQUIRED, pattern = ApiSchemas.AIRPORT_CODE_PATTERN, example = "LGW")
        String airportCode,
        @JsonUnwrapped PerformanceStats stats,
        @Schema(requiredMode = REQUIRED, description = "In date order.")
        List<DailyPerformance> dailyPerformance) {
}
