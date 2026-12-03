package com.example.turnperformance.model;

import java.time.LocalDateTime;

/** A validated event from the feed. Times are airport-local and carry no zone. */
public record TurnEvent(
        String eventId,
        String flightNumber,
        String airportCode,
        EventType type,
        EventState state,
        LocalDateTime occurredAt) {
}
