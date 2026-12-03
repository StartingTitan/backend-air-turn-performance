package com.example.turnperformance.ingest;

import com.example.turnperformance.model.EventState;
import com.example.turnperformance.model.EventType;
import com.example.turnperformance.model.TurnEvent;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Validates one raw event against the event contract.
 * Returns the parsed event, or throws {@link IllegalArgumentException} saying how it breaks the contract.
 * */
final class EventParser {

    private static final Pattern AIRPORT_CODE = Pattern.compile("[A-Z]{3}");

    private EventParser() {
    }

    static TurnEvent parse(RawTurnEvent rawEvent) {
        if (rawEvent == null) {
            throw new IllegalArgumentException("null record");
        }
        if (isBlank(rawEvent.eventId()) || isBlank(rawEvent.flightNumber())) {
            throw new IllegalArgumentException("missing eventId or flightNumber");
        }
        if (rawEvent.airportCode() == null || !AIRPORT_CODE.matcher(rawEvent.airportCode()).matches()) {
            throw new IllegalArgumentException("invalid airportCode '" + rawEvent.airportCode() + "'");
        }
        EventType type = EventType.fromFeedName(rawEvent.eventType())
                .orElseThrow(() -> new IllegalArgumentException("unknown eventType '" + rawEvent.eventType() + "'"));
        EventState state = EventState.fromFeedName(rawEvent.state())
                .orElseThrow(() -> new IllegalArgumentException("unknown state '" + rawEvent.state() + "'"));
        if (!type.allows(state)) {
            throw new IllegalArgumentException(type.feedName() + " cannot be " + state);
        }
        return new TurnEvent(rawEvent.eventId(), rawEvent.flightNumber(), rawEvent.airportCode(), type, state, parseLocal(rawEvent.eventDateTime()));
    }

    /** ISO local date-time only: a value with a zone or offset breaks the contract. */
    private static LocalDateTime parseLocal(String eventDateTime) {
        if (eventDateTime == null) {
            throw new IllegalArgumentException("missing eventDateTime");
        }
        try {
            return LocalDateTime.parse(eventDateTime);
        } catch (DateTimeParseException invalidDateTime) {
            throw new IllegalArgumentException("invalid eventDateTime '" + eventDateTime + "'");
        }
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
