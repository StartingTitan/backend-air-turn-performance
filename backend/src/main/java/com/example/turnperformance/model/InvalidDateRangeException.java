package com.example.turnperformance.model;

/** The requested date range is not a valid inclusive range. */
public class InvalidDateRangeException extends RuntimeException {

    public InvalidDateRangeException(String message) {
        super(message);
    }
}
