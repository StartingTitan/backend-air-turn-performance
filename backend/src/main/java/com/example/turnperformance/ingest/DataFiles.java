package com.example.turnperformance.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;

/** Shared failure handling for the data file sources, so each reports a bad file the same way. */
final class DataFiles {

    private static final Logger log = LoggerFactory.getLogger(DataFiles.class);

    private DataFiles() {
    }

    /** Logs why a data file could not be read and returns the exception that stops startup. */
    static IllegalStateException readFailure(String contents, Resource location, String reason, Throwable cause) {
        String message = "Could not read %s from %s: %s".formatted(contents, location.getDescription(), reason);
        log.error(message);
        return new IllegalStateException(message, cause);
    }
}
