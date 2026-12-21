package dev.patchday.error;

import io.micronaut.serde.annotation.Serdeable;

import java.util.Map;

/**
 * The single JSON error envelope used by every endpoint: {@code {"message": "...", "errors": {field: message}}}.
 */
@Serdeable
public record ErrorResponse(String message, Map<String, String> errors) {

    public ErrorResponse(String message) {
        this(message, Map.of());
    }
}
