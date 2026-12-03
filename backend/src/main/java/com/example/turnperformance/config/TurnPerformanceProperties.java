package com.example.turnperformance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

import java.util.List;

/**
 * @param eventsLocation     turn events
 * @param slasLocation       airport SLA table
 * @param corsAllowedOrigins browser origins allowed to call the API, such as the Vite dev server
 */
@ConfigurationProperties("turn-performance")
public record TurnPerformanceProperties(
        Resource eventsLocation,
        Resource slasLocation,
        List<String> corsAllowedOrigins) {

    public TurnPerformanceProperties {
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : List.copyOf(corsAllowedOrigins);
    }
}
