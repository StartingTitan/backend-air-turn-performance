package com.example.turnperformance.ingest;

import com.example.turnperformance.model.EventType;
import com.example.turnperformance.model.Turn;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static com.example.turnperformance.TestEvents.completeTurn;
import static com.example.turnperformance.TestEvents.event;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class TurnAssemblerTest {

    @Test
    void assemblesACompleteTurnWithOperationsInLifecycleOrder() {
        TurnAssembler.Assembly assembly = TurnAssembler.assemble(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));

        assertThat(assembly.turns()).singleElement().satisfies(turn -> {
            assertThat(turn.airportCode()).isEqualTo("LGW");
            assertThat(turn.flightNumber()).isEqualTo("EZY1");
            assertThat(turn.totalDuration()).isEqualTo(Duration.ofMinutes(34));
            assertThat(turn.operations()).extracting(operation -> operation.type()).containsExactly(
                    EventType.AIRCRAFT_UNLOADING, EventType.AIRCRAFT_CLEANING,
                    EventType.AIRCRAFT_LOADING, EventType.DEPARTURE_PREPARATION);
        });
        assertThat(assembly.report().warnings()).isEmpty();
    }

    @Test
    void doesNotDependOnTheOrderEventsArriveIn() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.addAll(completeTurn("EZY2", "LGW", "2026-08-03T07:00", 36));
        Collections.shuffle(events, new Random(42));

        assertThat(TurnAssembler.assemble(events).turns())
                .extracting(Turn::flightNumber, turn -> turn.totalDuration().toMinutes())
                .containsExactly(
                        tuple("EZY1", 34L),
                        tuple("EZY2", 36L));
    }

    @Test
    void dropsRedeliveredEventsWithTheSameId() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.add(events.get(0));
        events.add(events.get(9));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).hasSize(1);
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.DUPLICATE_EVENT, 2);
        assertThat(assembly.report().warnings()).isEmpty();
    }

    @Test
    void keepsTheFirstCopyWhenAnEventIdIsReusedWithDifferentContent() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        RawTurnEvent departure = events.get(9);
        events.add(new RawTurnEvent(departure.eventId(), "EZY1", "LGW", "aircraftDeparture", "COMPLETED", "2026-08-03T09:00:00"));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).singleElement()
                .satisfies(turn -> assertThat(turn.totalDuration()).isEqualTo(Duration.ofMinutes(34)));
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.CONFLICTING_DUPLICATE_EVENT, 1);
    }

    @Test
    void separatesTurnsThatReuseAFlightNumberOnDifferentDays() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.addAll(completeTurn("EZY1", "LGW", "2026-08-04T06:00", 39));

        assertThat(TurnAssembler.assemble(events).turns())
                .extracting(Turn::localDate, turn -> turn.totalDuration().toMinutes())
                .containsExactly(
                        tuple(LocalDate.parse("2026-08-03"), 34L),
                        tuple(LocalDate.parse("2026-08-04"), 39L));
    }

    @Test
    void separatesTheSameFlightNumberAtDifferentAirports() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.addAll(completeTurn("EZY1", "AMS", "2026-08-03T06:00", 40));

        assertThat(TurnAssembler.assemble(events).turns()).extracting(Turn::airportCode).containsExactlyInAnyOrder("LGW", "AMS");
    }

    @Test
    void keepsATurnThatCrossesMidnightWholeAndDatesItByArrival() {
        TurnAssembler.Assembly assembly = TurnAssembler.assemble(completeTurn("EZY1", "LGW", "2026-08-03T23:45", 30));

        assertThat(assembly.turns()).singleElement().satisfies(turn -> {
            assertThat(turn.localDate()).isEqualTo(LocalDate.parse("2026-08-03"));
            assertThat(turn.departureAt()).isEqualTo(LocalDateTime.parse("2026-08-04T00:15"));
            assertThat(turn.operations()).hasSize(4);
        });
    }

    @Test
    void excludesATurnWithoutADeparture() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.remove(9);

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).isEmpty();
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.INCOMPLETE_TURN, 1);
    }

    @Test
    void excludesATurnWhoseDepartureIsMissingBeforeTheNextArrival() {
        List<RawTurnEvent> first = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        first.remove(9);
        List<RawTurnEvent> events = new ArrayList<>(first);
        events.addAll(completeTurn("EZY1", "LGW", "2026-08-04T06:00", 30));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).singleElement()
                .satisfies(turn -> assertThat(turn.localDate()).isEqualTo(LocalDate.parse("2026-08-04")));
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.INCOMPLETE_TURN, 1);
    }

    @Test
    void dropsEventsThatBelongToNoTurn() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.remove(0);

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).isEmpty();
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.ORPHAN_EVENT, 9);
    }

    @Test
    void omitsAnOperationMissingOneOfItsEventsButKeepsTheTurn() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.removeIf(event -> event.eventType().equals("aircraftCleaning") && event.state().equals("COMPLETED"));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).singleElement().satisfies(turn -> {
            assertThat(turn.totalDuration()).isEqualTo(Duration.ofMinutes(34));
            assertThat(turn.operations()).extracting(operation -> operation.type()).doesNotContain(EventType.AIRCRAFT_CLEANING);
        });
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.OMITTED_OPERATION, 1);
    }

    @Test
    void keepsTheEarlierOfTwoDifferentEventsForTheSameStep() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.add(event("EZY1", "LGW", "aircraftLoading", "COMPLETED", "2026-08-03T06:20:00"));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns().getFirst().operations())
                .filteredOn(operation -> operation.type() == EventType.AIRCRAFT_LOADING)
                .singleElement()
                .satisfies(operation -> assertThat(operation.completedAt()).isEqualTo(LocalDateTime.parse("2026-08-03T06:06")));
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.REPEATED_LIFECYCLE_EVENT, 1);
    }

    @Test
    void rejectsEventsThatBreakTheContractWithoutLosingTheRest() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.add(event("EZY1", "LGW", "aircraftArrival", "STARTED", "2026-08-03T05:59:00"));
        events.add(event("EZY1", "LGW", "aircraftRefuelling", "STARTED", "2026-08-03T06:05:00"));
        events.add(event("EZY1", "LGW", "aircraftLoading", "started", "2026-08-03T06:05:00"));
        events.add(event("EZY1", "lgw", "aircraftLoading", "STARTED", "2026-08-03T06:05:00"));
        events.add(event("EZY1", "LGW", "aircraftLoading", "STARTED", "2026-08-03T06:05:00Z"));
        events.add(event("EZY1", "LGW", "aircraftLoading", "STARTED", null));
        events.add(null);

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns()).singleElement()
                .satisfies(turn -> assertThat(turn.totalDuration()).isEqualTo(Duration.ofMinutes(34)));
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.INVALID_EVENT, 7);
    }

    @Test
    void omitsAnOperationThatCompletesBeforeItStarts() {
        List<RawTurnEvent> events = new ArrayList<>(completeTurn("EZY1", "LGW", "2026-08-03T06:00", 34));
        events.removeIf(event -> event.eventType().equals("aircraftUnloading"));
        events.add(event("EZY1", "LGW", "aircraftUnloading", "STARTED", "2026-08-03T06:10:00"));
        events.add(event("EZY1", "LGW", "aircraftUnloading", "COMPLETED", "2026-08-03T06:05:00"));

        TurnAssembler.Assembly assembly = TurnAssembler.assemble(events);

        assertThat(assembly.turns().getFirst().operations()).extracting(operation -> operation.type())
                .doesNotContain(EventType.AIRCRAFT_UNLOADING);
        assertThat(assembly.report().issues()).containsEntry(IngestIssue.OMITTED_OPERATION, 1);
    }
}
