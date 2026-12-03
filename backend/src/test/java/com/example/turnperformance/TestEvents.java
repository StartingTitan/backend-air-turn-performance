package com.example.turnperformance;

import com.example.turnperformance.ingest.RawTurnEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class TestEvents {

    private static final AtomicInteger EVENT_IDS = new AtomicInteger();

    private TestEvents() {
    }

    public static RawTurnEvent event(String flightNumber, String airportCode, String eventType, String state, String eventDateTime) {
        return new RawTurnEvent("evt-" + EVENT_IDS.incrementAndGet(), flightNumber, airportCode, eventType, state, eventDateTime);
    }

    public static List<RawTurnEvent> completeTurn(String flightNumber, String airportCode, String arrivalDateTime, int totalMinutes) {
        LocalDateTime arrivalAt = LocalDateTime.parse(arrivalDateTime);
        List<RawTurnEvent> events = new ArrayList<>();
        events.add(event(flightNumber, airportCode, "aircraftArrival", "COMPLETED", arrivalAt.toString()));
        String[] operationTypes = {"aircraftUnloading", "aircraftCleaning", "aircraftLoading", "departurePreparation"};
        for (int i = 0; i < operationTypes.length; i++) {
            events.add(event(flightNumber, airportCode, operationTypes[i], "STARTED", arrivalAt.plusMinutes(2L * i + 1).toString()));
            events.add(event(flightNumber, airportCode, operationTypes[i], "COMPLETED", arrivalAt.plusMinutes(2L * i + 2).toString()));
        }
        events.add(event(flightNumber, airportCode, "aircraftDeparture", "COMPLETED", arrivalAt.plusMinutes(totalMinutes).toString()));
        return events;
    }
}
