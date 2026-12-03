package com.example.turnperformance.model.response;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/** Converts and rounds values for the API. Calculations use exact values; only the output is rounded. */
final class Minutes {

    private static final int DECIMAL_PLACES = 1;

    private Minutes() {
    }

    /** Elapsed minutes, keeping any seconds as a fraction (90 seconds is 1.5). */
    static double of(Duration duration) {
        return round(duration.toSeconds() / 60.0);
    }

    static double round(double unrounded) {
        return BigDecimal.valueOf(unrounded).setScale(DECIMAL_PLACES, RoundingMode.HALF_UP).doubleValue();
    }
}
