package dev.patchday.error;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Collects field-level validation messages in declaration order and throws them as a single
 * 400 response, so the UI can place each message next to the input that caused it.
 */
public final class FieldErrors {

    private final Map<String, String> errors = new LinkedHashMap<>();

    public FieldErrors require(String field, String value, String message) {
        if (value == null || value.isBlank()) {
            errors.putIfAbsent(field, message);
        }
        return this;
    }

    public FieldErrors maxLength(String field, String value, int max, String message) {
        if (value != null && value.length() > max) {
            errors.putIfAbsent(field, message);
        }
        return this;
    }

    public FieldErrors check(String field, boolean valid, String message) {
        if (!valid) {
            errors.putIfAbsent(field, message);
        }
        return this;
    }

    public FieldErrors add(String field, String message) {
        errors.putIfAbsent(field, message);
        return this;
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public Map<String, String> asMap() {
        return errors;
    }

    public void throwIfAny(String field, String message) {
        if (!errors.isEmpty()) {
            throw ApiException.badRequest(message, errors);
        }
    }
}
