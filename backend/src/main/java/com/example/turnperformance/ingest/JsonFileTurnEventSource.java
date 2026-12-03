package com.example.turnperformance.ingest;

import com.example.turnperformance.config.TurnPerformanceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Reads events from the JSON array export configured by {@code turn-performance.events-location}.
 * If the file is missing or is not a JSON array, startup stops with a message naming the file.
 * Bad events inside a valid array are left to {@link TurnAssembler}, which rejects them one by one.
 */
@Component
public class JsonFileTurnEventSource implements TurnEventSource {

    private static final Logger log = LoggerFactory.getLogger(JsonFileTurnEventSource.class);

    private final Resource location;
    private final JsonMapper jsonMapper;

    public JsonFileTurnEventSource(TurnPerformanceProperties properties, JsonMapper jsonMapper) {
        this.location = properties.eventsLocation();
        this.jsonMapper = jsonMapper;
    }

    @Override
    public List<RawTurnEvent> fetchEvents() {
        List<RawTurnEvent> events;
        try (InputStream eventsJson = location.getInputStream()) {
            events = jsonMapper.readValue(eventsJson, new TypeReference<>() { });
        } catch (IOException | JacksonException readError) {
            throw DataFiles.readFailure("turn events", location, readError.getMessage(), readError);
        }
        if (events == null) {
            throw DataFiles.readFailure("turn events", location, "expected a JSON array", null);
        }
        log.info("Read {} turn events from {}", events.size(), location.getDescription());
        return events;
    }
}
