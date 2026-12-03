package com.example.turnperformance.ingest;

/** The kinds of problem found in the feed while turning events into turns. */
public enum IngestIssue {
    DUPLICATE_EVENT,
    CONFLICTING_DUPLICATE_EVENT,
    INVALID_EVENT,
    REPEATED_LIFECYCLE_EVENT,
    ORPHAN_EVENT,
    INCOMPLETE_TURN,
    OMITTED_OPERATION
}
