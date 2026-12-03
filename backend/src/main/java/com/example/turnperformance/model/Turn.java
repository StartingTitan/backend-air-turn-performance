package com.example.turnperformance.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A complete turn: an aircraft's time on stand from its arrival to its departure.
 */
public record Turn(
        String airportCode,
        String flightNumber,
        LocalDateTime arrivalAt,
        LocalDateTime departureAt,
        List<Operation> operations) {

    public Turn {
        operations = List.copyOf(operations);
    }

    /** A turn belongs to the local calendar date of its arrival, even if it departs after midnight. */
    public LocalDate localDate() {
        return arrivalAt.toLocalDate();
    }

    public Duration totalDuration() {
        return Duration.between(arrivalAt, departureAt);
    }

    public boolean meets(AirportSla sla) {
        return totalDuration().compareTo(Duration.ofMinutes(sla.targetTurnMinutes())) <= 0;
    }
}
