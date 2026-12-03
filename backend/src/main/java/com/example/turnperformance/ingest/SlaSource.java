package com.example.turnperformance.ingest;

import com.example.turnperformance.model.AirportSla;

import java.util.List;

public interface SlaSource {

    List<AirportSla> fetchSlas();
}
