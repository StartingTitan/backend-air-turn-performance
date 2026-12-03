package com.example.turnperformance.model.response;

import com.example.turnperformance.model.ApiSchemas;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Performance for one local date. Only dates with turns are listed.", accessMode = READ_ONLY)
public record DailyPerformance(
        @Schema(requiredMode = REQUIRED, example = "2026-08-03")
        LocalDate date,
        @Schema(requiredMode = REQUIRED, minimum = "1", example = "4")
        int turnCount,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "33.0", description = ApiSchemas.MINUTES)
        double averageTurnMinutes,
        @Schema(requiredMode = REQUIRED, minimum = "0", maximum = "100", example = "100.0",
                description = ApiSchemas.PERCENTAGE)
        double slaCompliancePercentage) {

    public static DailyPerformance of(LocalDate date, PerformanceStats stats) {
        return new DailyPerformance(date, stats.turnCount(), stats.averageTurnMinutes(), stats.slaCompliancePercentage());
    }
}
