package com.example.turnperformance.repository;

import com.example.turnperformance.ingest.TurnAssembler;
import com.example.turnperformance.ingest.TurnEventSource;
import com.example.turnperformance.model.DateRange;
import com.example.turnperformance.model.Turn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class TurnRepository {

    private static final Logger log = LoggerFactory.getLogger(TurnRepository.class);

    private final List<Turn> turns;

    public TurnRepository(TurnEventSource source) {
        TurnAssembler.Assembly assembly = TurnAssembler.assemble(source.fetchEvents());
        this.turns = assembly.turns();
        log.info(assembly.report().summary());
        assembly.report().warnings().forEach(log::warn);
        if (turns.isEmpty()) {
            log.warn("No complete turns were assembled, so every performance response will be empty");
        }
    }

    public List<Turn> find(String airportCode, DateRange range) {
        return turns.stream()
                .filter(turn -> turn.airportCode().equals(airportCode))
                .filter(turn -> range.contains(turn.localDate()))
                .toList();
    }
}
