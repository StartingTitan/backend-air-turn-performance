package com.example.turnperformance.model.response;

import com.example.turnperformance.model.AirportSla;
import com.example.turnperformance.model.ApiSchemas;
import com.example.turnperformance.model.Turn;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "One complete turn, from arrival to departure.", accessMode = READ_ONLY)
public record TurnDetail(
        @Schema(requiredMode = REQUIRED, example = "EZY8101",
                description = "Unique within a local date, but reused on other dates.")
        String flightNumber,
        @Schema(requiredMode = REQUIRED, type = "string", pattern = ApiSchemas.LOCAL_DATE_TIME_PATTERN,
                example = "2026-08-03T06:02:00", description = ApiSchemas.LOCAL_DATE_TIME)
        LocalDateTime arrivalDateTime,
        @Schema(requiredMode = REQUIRED, type = "string", pattern = ApiSchemas.LOCAL_DATE_TIME_PATTERN,
                example = "2026-08-03T06:33:00", description = ApiSchemas.LOCAL_DATE_TIME)
        LocalDateTime departureDateTime,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "31.0", description = ApiSchemas.MINUTES)
        double totalTurnMinutes,
        @Schema(requiredMode = REQUIRED, minimum = "1", example = "40")
        int slaTargetMinutes,
        @Schema(requiredMode = REQUIRED, example = "true",
                description = "`true` when the exact turn time is less than or equal to the target.")
        boolean metSla,
        @Schema(requiredMode = REQUIRED, description = "In lifecycle order. An operation is left out when the "
                + "feed lacks its STARTED or COMPLETED event, or when it completes before it starts.")
        List<TurnOperation> operations) {

    public static TurnDetail of(Turn turn, AirportSla sla) {
        return new TurnDetail(
                turn.flightNumber(),
                turn.arrivalAt(),
                turn.departureAt(),
                Minutes.of(turn.totalDuration()),
                sla.targetTurnMinutes(),
                turn.meets(sla),
                turn.operations().stream().map(TurnOperation::of).toList());
    }
}
