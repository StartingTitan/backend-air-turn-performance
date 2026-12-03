package com.example.turnperformance.service;

/** The airport has no SLA definition, so the API does not know it. */
public class UnknownAirportException extends RuntimeException {

    private final String airportCode;

    public UnknownAirportException(String airportCode) {
        super("Unknown airport: " + airportCode);
        this.airportCode = airportCode;
    }

    public String airportCode() {
        return airportCode;
    }
}
