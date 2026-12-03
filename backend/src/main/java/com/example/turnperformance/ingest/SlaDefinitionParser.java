package com.example.turnperformance.ingest;

import com.example.turnperformance.model.AirportSla;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads airport SLAs from table in {@code data/airport-slas.md}.
 * Header, divider and prose lines are ignored.
 */
public final class SlaDefinitionParser {

    private static final Pattern ROW = Pattern.compile(
            "^\\|[^|]*\\|\\s*`?([A-Z]{3})`?\\s*\\|\\s*(\\d+)\\s*minutes?\\s*\\|\\s*$");

    private SlaDefinitionParser() {
    }

    public static List<AirportSla> parse(String markdown) {
        List<AirportSla> slas = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String line : markdown.split("\\R")) {
            Matcher row = ROW.matcher(line.strip());
            if (!row.matches()) {
                continue;
            }
            String airportCode = row.group(1);
            int minutes = Integer.parseInt(row.group(2));
            if (!seen.add(airportCode)) {
                throw new IllegalStateException("SLA for " + airportCode + " is defined more than once");
            }
            if (minutes <= 0) {
                throw new IllegalStateException("SLA for " + airportCode + " must be a positive number of minutes");
            }
            slas.add(new AirportSla(airportCode, minutes));
        }
        if (slas.isEmpty()) {
            throw new IllegalStateException("No airport SLAs found in the SLA definitions");
        }
        return List.copyOf(slas);
    }
}
