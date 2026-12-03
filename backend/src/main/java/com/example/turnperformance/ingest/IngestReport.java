package com.example.turnperformance.ingest;

import java.util.List;
import java.util.Map;

/**
 * What happened to the feed on its way to becoming turns. Logged at startup so data-quality problems in
 * the legacy export are visible rather than silently changing the numbers.
 */
public record IngestReport(int eventsReceived, int turnsAssembled, Map<IngestIssue, Integer> issues, List<String> warnings) {

    public IngestReport {
        issues = Map.copyOf(issues);
        warnings = List.copyOf(warnings);
    }

    public String summary() {
        return "Assembled %d turns from %d events; issues: %s".formatted(turnsAssembled, eventsReceived, issues);
    }
}
