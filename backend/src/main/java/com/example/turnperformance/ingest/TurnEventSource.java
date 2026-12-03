package com.example.turnperformance.ingest;

import java.util.List;

/**
 * Supplies turn events.
 */
public interface TurnEventSource {

    List<RawTurnEvent> fetchEvents();
}
