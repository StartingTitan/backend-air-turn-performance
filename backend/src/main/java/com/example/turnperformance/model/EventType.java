package com.example.turnperformance.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

/**
 * The six lifecycle events of a turn, in the order they happen.
 */
public enum EventType {
    AIRCRAFT_ARRIVAL("aircraftArrival", true),
    AIRCRAFT_UNLOADING("aircraftUnloading", false),
    AIRCRAFT_CLEANING("aircraftCleaning", false),
    AIRCRAFT_LOADING("aircraftLoading", false),
    DEPARTURE_PREPARATION("departurePreparation", false),
    AIRCRAFT_DEPARTURE("aircraftDeparture", true);

    private final String feedName;
    private final boolean milestone;

    EventType(String feedName, boolean milestone) {
        this.feedName = feedName;
        this.milestone = milestone;
    }

    @JsonValue
    public String feedName() {
        return feedName;
    }

    /** Milestones are emitted once as COMPLETED; operations are emitted as STARTED then COMPLETED. */
    public boolean isMilestone() {
        return milestone;
    }

    public boolean allows(EventState state) {
        return !milestone || state == EventState.COMPLETED;
    }

    public static Optional<EventType> fromFeedName(String feedName) {
        return Arrays.stream(values()).filter(type -> type.feedName.equals(feedName)).findFirst();
    }
}
