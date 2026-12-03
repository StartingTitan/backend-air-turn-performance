package com.example.turnperformance.ingest;

import com.example.turnperformance.config.TurnPerformanceProperties;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A missing or corrupt data file stops startup with a message that names the file. */
class DataLoadingTest {

    private static final Resource MISSING_FILE = new ClassPathResource("data/missing.json");

    @Test
    void rejectsAMissingEventsFile() {
        assertThatThrownBy(() -> events(MISSING_FILE).fetchEvents())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Could not read turn events from class path resource [data/missing.json]");
    }

    @Test
    void rejectsEventsThatAreNotAJsonArray() {
        assertThatThrownBy(() -> events(fileContaining("{\"eventId\": ")).fetchEvents()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> events(fileContaining("{\"eventId\": \"e1\"}")).fetchEvents()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> events(fileContaining("null")).fetchEvents())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expected a JSON array");
    }

    @Test
    void readsAnEmptyArrayAsNoEvents() {
        assertThat(events(fileContaining("[]")).fetchEvents()).isEmpty();
    }

    @Test
    void rejectsAMissingSlaFileOrOneWithoutAnSlaTable() {
        assertThatThrownBy(() -> slas(MISSING_FILE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Could not read airport SLAs");
        assertThatThrownBy(() -> slas(fileContaining("# Airport SLAs\n\nNo table here.")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No airport SLAs found");
    }

    private static JsonFileTurnEventSource events(Resource location) {
        return new JsonFileTurnEventSource(new TurnPerformanceProperties(location, null, null), JsonMapper.builder().build());
    }

    private static void slas(Resource location) {
        new MarkdownSlaSource(new TurnPerformanceProperties(null, location, null)).fetchSlas();
    }

    private static Resource fileContaining(String contents) {
        return new ByteArrayResource(contents.getBytes(StandardCharsets.UTF_8), "test data");
    }
}
