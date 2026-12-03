package com.example.turnperformance.repository;

import com.example.turnperformance.ingest.SlaSource;
import com.example.turnperformance.model.AirportSla;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The airport SLAs
 */
@Component
public class SlaRepository {

    private final Map<String, AirportSla> byAirport = new LinkedHashMap<>();

    public SlaRepository(SlaSource source) {
        source.fetchSlas().forEach(sla -> byAirport.put(sla.airportCode(), sla));
    }

    public List<AirportSla> all() {
        return List.copyOf(byAirport.values());
    }

    public Optional<AirportSla> forAirport(String airportCode) {
        return Optional.ofNullable(byAirport.get(airportCode));
    }
}
