package com.example.turnperformance.model;

import java.util.Arrays;
import java.util.Optional;

public enum EventState {
    STARTED,
    COMPLETED;

    public static Optional<EventState> fromFeedName(String feedName) {
        return Arrays.stream(values()).filter(state -> state.name().equals(feedName)).findFirst();
    }
}
