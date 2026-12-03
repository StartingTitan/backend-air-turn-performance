package com.example.turnperformance.model.response;

import com.example.turnperformance.model.ApiSchemas;
import com.example.turnperformance.model.EventType;
import com.example.turnperformance.model.Operation;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "One timed operation within a turn.", accessMode = READ_ONLY)
public record TurnOperation(
        @Schema(requiredMode = REQUIRED, type = "string", example = "aircraftUnloading",
                allowableValues = {"aircraftUnloading", "aircraftCleaning", "aircraftLoading", "departurePreparation"})
        EventType eventType,
        @Schema(requiredMode = REQUIRED, type = "string", pattern = ApiSchemas.LOCAL_DATE_TIME_PATTERN,
                example = "2026-08-03T06:04:00", description = ApiSchemas.LOCAL_DATE_TIME)
        LocalDateTime startedAt,
        @Schema(requiredMode = REQUIRED, type = "string", pattern = ApiSchemas.LOCAL_DATE_TIME_PATTERN,
                example = "2026-08-03T06:10:00", description = ApiSchemas.LOCAL_DATE_TIME)
        LocalDateTime completedAt,
        @Schema(requiredMode = REQUIRED, minimum = "0", example = "6.0", description = ApiSchemas.MINUTES)
        double durationMinutes) {

    static TurnOperation of(Operation operation) {
        return new TurnOperation(
                operation.type(), operation.startedAt(), operation.completedAt(), Minutes.of(operation.duration()));
    }
}
