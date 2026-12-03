package com.example.turnperformance.service;

import com.example.turnperformance.model.AirportSla;
import com.example.turnperformance.model.DateRange;
import com.example.turnperformance.model.Turn;
import com.example.turnperformance.model.response.AirportPerformance;
import com.example.turnperformance.model.response.AirportSummary;
import com.example.turnperformance.model.response.DailyPerformance;
import com.example.turnperformance.model.response.NetworkPerformance;
import com.example.turnperformance.model.response.PerformanceStats;
import com.example.turnperformance.model.response.TurnDetail;
import com.example.turnperformance.repository.SlaRepository;
import com.example.turnperformance.repository.TurnRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.TreeMap;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

/** Calculates turn performance against each airport's SLA for an inclusive range of local dates. */
@Service
public class PerformanceService {

    private final SlaRepository slas;
    private final TurnRepository turns;

    public PerformanceService(SlaRepository slas, TurnRepository turns) {
        this.slas = slas;
        this.turns = turns;
    }

    public NetworkPerformance network(DateRange range) {
        List<AirportSummary> airports = slas.all().stream()
                .map(sla -> {
                    List<Turn> airportTurns = turns.find(sla.airportCode(), range);
                    return new AirportSummary(sla.airportCode(), PerformanceStats.of(airportTurns, sla), daily(airportTurns, sla));
                })
                .filter(summary -> summary.stats().turnCount() > 0)
                .toList();
        return new NetworkPerformance(range.from(), range.to(), airports);
    }

    public AirportPerformance airport(String airportCode, DateRange range) {
        AirportSla sla = slas.forAirport(airportCode).orElseThrow(() -> new UnknownAirportException(airportCode));
        List<Turn> airportTurns = turns.find(airportCode, range);
        return new AirportPerformance(
                airportCode,
                range.from(),
                range.to(),
                PerformanceStats.of(airportTurns, sla),
                daily(airportTurns, sla),
                airportTurns.stream().map(turn -> TurnDetail.of(turn, sla)).toList());
    }

    /** Days with at least one turn, in date order. Days without turns are left out rather than shown as zero. */
    private static List<DailyPerformance> daily(List<Turn> airportTurns, AirportSla sla) {
        return airportTurns.stream()
                .collect(groupingBy(Turn::localDate, TreeMap::new, toList()))
                .entrySet().stream()
                .map(turnsOnDate -> DailyPerformance.of(turnsOnDate.getKey(), PerformanceStats.of(turnsOnDate.getValue(), sla)))
                .toList();
    }
}
