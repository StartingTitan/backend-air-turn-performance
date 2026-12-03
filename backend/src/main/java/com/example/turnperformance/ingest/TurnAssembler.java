package com.example.turnperformance.ingest;

import com.example.turnperformance.model.EventState;
import com.example.turnperformance.model.EventType;
import com.example.turnperformance.model.Operation;
import com.example.turnperformance.model.Turn;
import com.example.turnperformance.model.TurnEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.example.turnperformance.ingest.IngestIssue.CONFLICTING_DUPLICATE_EVENT;
import static com.example.turnperformance.ingest.IngestIssue.DUPLICATE_EVENT;
import static com.example.turnperformance.ingest.IngestIssue.INCOMPLETE_TURN;
import static com.example.turnperformance.ingest.IngestIssue.INVALID_EVENT;
import static com.example.turnperformance.ingest.IngestIssue.OMITTED_OPERATION;
import static com.example.turnperformance.ingest.IngestIssue.ORPHAN_EVENT;
import static com.example.turnperformance.ingest.IngestIssue.REPEATED_LIFECYCLE_EVENT;

/**
 * Turns an unordered, possibly repetitive event feed into complete turns.
 */
public final class TurnAssembler {

    /** Replays events by time. At equal times, the lifecycle order decides, so arrival comes first. */
    private static final Comparator<TurnEvent> REPLAY_ORDER = Comparator
            .comparing(TurnEvent::occurredAt)
            .thenComparing(TurnEvent::type)
            .thenComparing(TurnEvent::state);

    private final Map<IngestIssue, Integer> issues = new EnumMap<>(IngestIssue.class);
    private final List<String> warnings = new ArrayList<>();

    private TurnAssembler() {
    }

    public static Assembly assemble(List<RawTurnEvent> rawEvents) {
        return new TurnAssembler().run(rawEvents);
    }

    private Assembly run(List<RawTurnEvent> rawEvents) {
        Map<FlightAtAirport, List<TurnEvent>> eventsByFlight = new LinkedHashMap<>();
        for (TurnEvent event : deduplicate(rawEvents)) {
            eventsByFlight.computeIfAbsent(new FlightAtAirport(event.airportCode(), event.flightNumber()), flight -> new ArrayList<>())
                    .add(event);
        }

        List<Turn> turns = new ArrayList<>();
        eventsByFlight.forEach((flight, flightEvents) -> turns.addAll(replay(flight, flightEvents)));
        turns.sort(Comparator.comparing(Turn::arrivalAt).thenComparing(Turn::airportCode).thenComparing(Turn::flightNumber));

        return new Assembly(turns, new IngestReport(rawEvents.size(), turns.size(), issues, warnings));
    }

    /** Parses each event and keeps the first copy of each {@code eventId}. */
    private List<TurnEvent> deduplicate(List<RawTurnEvent> rawEvents) {
        Map<String, TurnEvent> byId = new LinkedHashMap<>();
        for (RawTurnEvent rawEvent : rawEvents) {
            TurnEvent event;
            try {
                event = EventParser.parse(rawEvent);
            } catch (IllegalArgumentException invalidEvent) {
                warn(INVALID_EVENT, "Rejected event %s: %s", rawEvent == null ? "?" : rawEvent.eventId(), invalidEvent.getMessage());
                continue;
            }
            TurnEvent existing = byId.putIfAbsent(event.eventId(), event);
            if (existing == null) {
                continue;
            }
            if (existing.equals(event)) {
                count(DUPLICATE_EVENT);
            } else {
                warn(CONFLICTING_DUPLICATE_EVENT, "Event %s was delivered twice with different content; kept the first copy",
                        event.eventId());
            }
        }
        return new ArrayList<>(byId.values());
    }

    private List<Turn> replay(FlightAtAirport flight, List<TurnEvent> events) {
        List<Turn> turns = new ArrayList<>();
        events.sort(REPLAY_ORDER);
        OpenTurn openTurn = null;

        for (TurnEvent event : events) {
            if (event.type() == EventType.AIRCRAFT_ARRIVAL) {
                if (openTurn != null) {
                    warn(INCOMPLETE_TURN, "Excluded %s arriving %s: another arrival came before its departure", flight, openTurn.arrivedAt());
                }
                openTurn = new OpenTurn(event);
            } else if (openTurn == null) {
                warn(ORPHAN_EVENT, "Dropped %s %s for %s at %s: no open turn", event.type().feedName(), event.state(), flight, event.occurredAt());
            } else if (!openTurn.record(event)) {
                warn(REPEATED_LIFECYCLE_EVENT, "Dropped repeated %s %s for %s at %s; kept the earlier one",
                        event.type().feedName(), event.state(), flight, event.occurredAt());
            } else if (event.type() == EventType.AIRCRAFT_DEPARTURE) {
                turns.add(complete(flight, openTurn));
                openTurn = null;
            }
        }
        if (openTurn != null) {
            warn(INCOMPLETE_TURN, "Excluded %s arriving %s: no departure", flight, openTurn.arrivedAt());
        }
        return turns;
    }

    private Turn complete(FlightAtAirport flight, OpenTurn openTurn) {
        List<Operation> operations = new ArrayList<>();
        for (EventType type : EventType.values()) {
            if (type.isMilestone()) {
                continue;
            }
            TurnEvent started = openTurn.get(type, EventState.STARTED);
            TurnEvent completed = openTurn.get(type, EventState.COMPLETED);
            if (started == null || completed == null || completed.occurredAt().isBefore(started.occurredAt())) {
                warn(OMITTED_OPERATION, "Omitted %s for %s arriving %s: it needs a STARTED event followed by a COMPLETED one",
                        type.feedName(), flight, openTurn.arrivedAt());
                continue;
            }
            operations.add(new Operation(type, started.occurredAt(), completed.occurredAt()));
        }
        TurnEvent departure = openTurn.get(EventType.AIRCRAFT_DEPARTURE, EventState.COMPLETED);
        return new Turn(flight.airportCode(), flight.flightNumber(), openTurn.arrivedAt(), departure.occurredAt(), operations);
    }

    private void count(IngestIssue issue) {
        issues.merge(issue, 1, Integer::sum);
    }

    private void warn(IngestIssue issue, String format, Object... args) {
        count(issue);
        warnings.add(format.formatted(args));
    }

    /** The turns built from the feed, plus a record of everything that was left. */
    public record Assembly(List<Turn> turns, IngestReport report) {
        public Assembly {
            turns = List.copyOf(turns);
        }
    }

    private record FlightAtAirport(String airportCode, String flightNumber) {
        @Override
        public String toString() {
            return flightNumber + " at " + airportCode;
        }
    }

    /** The lifecycle events seen so far for a turn whose departure has not arrived yet. */
    private static final class OpenTurn {
        private final Map<EventType, Map<EventState, TurnEvent>> events = new EnumMap<>(EventType.class);

        OpenTurn(TurnEvent arrival) {
            record(arrival);
        }

        LocalDateTime arrivedAt() {
            return get(EventType.AIRCRAFT_ARRIVAL, EventState.COMPLETED).occurredAt();
        }

        /** Keeps the first occurrence of each type and state. Returns false if this one repeats it. */
        boolean record(TurnEvent event) {
            return events.computeIfAbsent(event.type(), type -> new EnumMap<>(EventState.class))
                    .putIfAbsent(event.state(), event) == null;
        }

        TurnEvent get(EventType type, EventState state) {
            Map<EventState, TurnEvent> byState = events.get(type);
            return byState == null ? null : byState.get(state);
        }
    }
}
