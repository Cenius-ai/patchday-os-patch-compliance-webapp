package dev.patchday.error;

import io.micronaut.http.HttpStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An API failure that maps to a specific HTTP status plus optional field-level messages.
 * The message is always safe to show to a client; internals stay in the logs.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> errors;

    public ApiException(HttpStatus status, String message, Map<String, String> errors) {
        super(message);
        this.status = status;
        this.errors = errors == null ? Map.of() : Map.copyOf(errors);
    }

    public static ApiException badRequest(String message, Map<String, String> errors) {
        return new ApiException(HttpStatus.BAD_REQUEST, message, errors);
    }

    public static ApiException conflict(String message, Map<String, String> errors) {
        return new ApiException(HttpStatus.CONFLICT, message, errors);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message, Map.of());
    }

    public static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, message, Map.of());
    }

    /** Convenience for a single-field failure (duplicate hostname, duplicate advisory id, …). */
    public static ApiException fieldConflict(String field, String message) {
        Map<String, String> errors = new LinkedHashMap<>();
        errors.put(field, message);
        return conflict(message, errors);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
