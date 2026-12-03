package com.example.turnperformance.service;

import com.example.turnperformance.ingest.RawTurnEvent;
import com.example.turnperformance.model.AirportSla;
import com.example.turnperformance.model.DateRange;
import com.example.turnperformance.model.response.AirportPerformance;
import com.example.turnperformance.model.response.DailyPerformance;
import com.example.turnperformance.model.response.NetworkPerformance;
import com.example.turnperformance.model.response.TurnDetail;
import com.example.turnperformance.model.response.TurnOperation;
import com.example.turnperformance.repository.SlaRepository;
import com.example.turnperformance.repository.TurnRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.example.turnperformance.TestEvents.completeTurn;
import static com.example.turnperformance.TestEvents.event;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

class PerformanceServiceTest {

    private static final DateRange FIRST_WEEK = range("2026-08-03", "2026-08-09");

    private static PerformanceService serviceWith(List<RawTurnEvent> events) {
        SlaRepository slas = new SlaRepository(() -> List.of(new AirportSla("LGW", 40), new AirportSla("LTN", 35)));
        return new PerformanceService(slas, new TurnRepository(() -> events));
    }

    private static DateRange range(String from, String to) {
        return new DateRange(LocalDate.parse(from), LocalDate.parse(to));
    }

    @Test
    void aTurnExactlyOnTargetMeetsTheSla() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 40));
        events.addAll(completeTurn("EZY2", "LGW", "2026-08-03T07:00", 41));

        AirportPerformance lgw = serviceWith(events).airport("LGW", FIRST_WEEK);

        assertThat(lgw.turns()).extracting(TurnDetail::flightNumber, TurnDetail::metSla)
                .containsExactly(
                        tuple("EZY1", true),
                        tuple("EZY2", false));
        assertThat(lgw.stats().turnsMeetingSla()).isEqualTo(1);
        assertThat(lgw.stats().turnsMissingSla()).isEqualTo(1);
        assertThat(lgw.stats().slaCompliancePercentage()).isEqualTo(50.0);
    }

    @Test
    void secondsOverTheTargetMissTheSla() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 40));
        events.removeIf(event -> event.eventType().equals("aircraftDeparture"));
        events.add(event("EZY1", "LGW", "aircraftDeparture", "COMPLETED", "2026-08-03T06:40:30"));

        TurnDetail turn = serviceWith(events).airport("LGW", FIRST_WEEK).turns().getFirst();

        assertThat(turn.totalTurnMinutes()).isEqualTo(40.5);
        assertThat(turn.metSla()).isFalse();
    }

    @Test
    void averagesAndPercentagesAreRoundedToOneDecimalPlace() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 30));
        events.addAll(completeTurn("EZY2", "LGW", "2026-08-03T07:00", 31));
        events.addAll(completeTurn("EZY3", "LGW", "2026-08-03T08:00", 45));

        AirportPerformance lgw = serviceWith(events).airport("LGW", FIRST_WEEK);

        assertThat(lgw.stats().averageTurnMinutes()).isEqualTo(35.3);
        assertThat(lgw.stats().slaCompliancePercentage()).isEqualTo(66.7);
    }

    @Test
    void groupsDailyPerformanceByArrivalDateIncludingTurnsThatEndAfterMidnight() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 30));
        events.addAll(completeTurn("EZY2", "LGW", "2026-08-03T23:50", 50));
        events.addAll(completeTurn("EZY1", "LGW", "2026-08-05T06:00", 36));

        AirportPerformance lgw = serviceWith(events).airport("LGW", FIRST_WEEK);

        assertThat(lgw.dailyPerformance()).containsExactly(
                new DailyPerformance(LocalDate.parse("2026-08-03"), 2, 40.0, 50.0),
                new DailyPerformance(LocalDate.parse("2026-08-05"), 1, 36.0, 100.0));
    }

    @Test
    void includesBothEndsOfTheRange() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-02T23:59", 30));
        events.addAll(completeTurn("EZY2", "LGW", "2026-08-03T00:00", 30));
        events.addAll(completeTurn("EZY3", "LGW", "2026-08-04T23:59", 30));
        events.addAll(completeTurn("EZY4", "LGW", "2026-08-05T00:00", 30));

        AirportPerformance lgw = serviceWith(events).airport("LGW", range("2026-08-03", "2026-08-04"));

        assertThat(lgw.turns()).extracting(TurnDetail::arrivalDateTime).extracting(LocalDate::from)
                .containsExactly(LocalDate.parse("2026-08-03"), LocalDate.parse("2026-08-04"));
    }

    @Test
    void reportsZerosAndEmptyCollectionsWhenTheRangeHasNoTurns() {
        PerformanceService service = serviceWith(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 30));
        DateRange empty = range("2026-09-01", "2026-09-30");

        AirportPerformance lgw = service.airport("LGW", empty);

        assertThat(lgw.stats().turnCount()).isZero();
        assertThat(lgw.stats().averageTurnMinutes()).isZero();
        assertThat(lgw.stats().slaCompliancePercentage()).isZero();
        assertThat(lgw.dailyPerformance()).isEmpty();
        assertThat(lgw.turns()).isEmpty();
        assertThat(service.network(empty).airports()).isEmpty();
    }

    @Test
    void networkListsOnlyAirportsWithTurnsInTheRange() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LTN", "2026-08-03T06:00", 30));
        events.addAll(completeTurn("EZY2", "LTN", "2026-08-03T07:00", 40));

        NetworkPerformance network = serviceWith(events).network(FIRST_WEEK);

        assertThat(network.airports()).singleElement().satisfies(ltn -> {
            assertThat(ltn.airportCode()).isEqualTo("LTN");
            assertThat(ltn.stats().turnCount()).isEqualTo(2);
            assertThat(ltn.stats().averageTurnMinutes()).isEqualTo(35.0);
            assertThat(ltn.stats().turnsMeetingSla()).isEqualTo(1);
            assertThat(ltn.stats().slaCompliancePercentage()).isEqualTo(50.0);
        });
    }

    @Test
    void ignoresTurnsAtAirportsWithoutAnSla() {
        PerformanceService service = serviceWith(completeTurn("EZY1", "XYZ", "2026-08-03T06:00", 30));

        assertThat(service.network(FIRST_WEEK).airports()).isEmpty();
        assertThatExceptionOfType(UnknownAirportException.class).isThrownBy(() -> service.airport("XYZ", FIRST_WEEK));
    }

    @Test
    void reportsOperationDurations() {
        AirportPerformance lgw = serviceWith(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 30)).airport("LGW", FIRST_WEEK);

        assertThat(lgw.turns().getFirst().operations())
                .extracting(TurnOperation::durationMinutes)
                .containsExactly(1.0, 1.0, 1.0, 1.0);
    }
}
