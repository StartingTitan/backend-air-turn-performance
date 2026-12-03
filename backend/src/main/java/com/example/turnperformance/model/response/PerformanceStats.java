package com.example.turnperformance.model.response;

import com.example.turnperformance.model.AirportSla;
import com.example.turnperformance.model.ApiSchemas;
import com.example.turnperformance.model.Turn;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The headline measures for a set of turns at one airport. An empty set yields zeros, never invented data. */
@Schema(description = "The headline measures, shared by the network summary and the airport detail.",
        accessMode = READ_ONLY)
public record PerformanceStats(
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "4")
        int turnCount,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "33.0", description = ApiSchemas.MINUTES)
        double averageTurnMinutes,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "4")
        int turnsMeetingSla,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "0")
        int turnsMissingSla,
        @Schema(requiredMode = REQUIRED, minimum = "0", maximum = "100", example = "100.0",
                description = ApiSchemas.PERCENTAGE)
        double slaCompliancePercentage) {

    public static PerformanceStats of(List<Turn> turns, AirportSla sla) {
        int turnCount = turns.size();
        if (turnCount == 0) {
            return new PerformanceStats(0, 0, 0, 0, 0);
        }
        int turnsMeetingSla = (int) turns.stream().filter(turn -> turn.meets(sla)).count();
        double averageSeconds = turns.stream().mapToLong(turn -> turn.totalDuration().toSeconds()).average().orElseThrow();
        return new PerformanceStats(
                turnCount,
                Minutes.round(averageSeconds / 60.0),
                turnsMeetingSla,
                turnCount - turnsMeetingSla,
                Minutes.round(turnsMeetingSla * 100.0 / turnCount));
    }
}
