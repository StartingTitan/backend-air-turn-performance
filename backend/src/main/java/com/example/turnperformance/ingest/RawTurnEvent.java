package com.example.turnperformance.ingest;

/**
 * An event exactly as it appears in the feed.
 */
public record RawTurnEvent(
        String eventId,
        String flightNumber,
        String airportCode,
        String eventType,
        String state,
        String eventDateTime) {
}
