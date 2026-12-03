package com.example.turnperformance.ingest;

import com.example.turnperformance.config.TurnPerformanceProperties;
import com.example.turnperformance.model.AirportSla;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Reads the airport SLAs from the Markdown file configured by {@code turn-performance.slas-location}.
 * If the file is missing or has no valid SLA table, startup stops with a message naming the file.
 */
@Component
public class MarkdownSlaSource implements SlaSource {

    private static final Logger log = LoggerFactory.getLogger(MarkdownSlaSource.class);

    private final Resource location;

    public MarkdownSlaSource(TurnPerformanceProperties properties) {
        this.location = properties.slasLocation();
    }

    @Override
    public List<AirportSla> fetchSlas() {
        List<AirportSla> slas;
        try {
            slas = SlaDefinitionParser.parse(location.getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException | IllegalStateException readError) {
            throw DataFiles.readFailure("airport SLAs", location, readError.getMessage(), readError);
        }
        log.info("Loaded {} airport SLAs from {}", slas.size(), location.getDescription());
        return slas;
    }
}
