package com.example.turnperformance.model;


public final class ApiSchemas {

    public static final String AIRPORT_CODE_PATTERN = "^[A-Z]{3}$";

    public static final String LOCAL_DATE_TIME_PATTERN = "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$";
    public static final String LOCAL_DATE_TIME = "Airport-local date and time without a timezone or offset.";

    public static final String MINUTES = "Elapsed minutes, rounded half up to one decimal place.";
    public static final String PERCENTAGE = "Rounded half up to one decimal place. `0` when there are no turns.";

    private ApiSchemas() {
    }
}
