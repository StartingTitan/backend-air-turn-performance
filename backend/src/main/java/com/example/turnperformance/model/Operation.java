package com.example.turnperformance.model;

import java.time.Duration;
import java.time.LocalDateTime;

/** One of the four timed operations within a turn.*/
public record Operation(EventType type, LocalDateTime startedAt, LocalDateTime completedAt) {

    public Duration duration() {
        return Duration.between(startedAt, completedAt);
    }
}
