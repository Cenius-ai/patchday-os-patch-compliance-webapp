package dev.patchday.service;

import dev.patchday.domain.Environment;
import dev.patchday.domain.OsFamily;
import dev.patchday.domain.PatchStatus;
import dev.patchday.domain.PatchType;
import dev.patchday.domain.Severity;
import dev.patchday.error.FieldErrors;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Parses the string values that arrive in JSON bodies into domain enums and temporal types,
 * recording a field-level message instead of throwing a decoding error when they are wrong.
 */
public final class RequestParsers {

    private RequestParsers() {
    }

    public static OsFamily osFamily(String raw, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("osFamily", "Choose an operating system family.");
            return null;
        }
        try {
            return OsFamily.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("osFamily", "Choose one of RHEL, UBUNTU, SLES or DEBIAN.");
            return null;
        }
    }

    public static Environment environment(String raw, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("environment", "Choose an environment.");
            return null;
        }
        try {
            return Environment.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("environment", "Choose one of PRODUCTION, STAGING or LAB.");
            return null;
        }
    }

    public static Severity severity(String raw, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("severity", "Choose a severity.");
            return null;
        }
        try {
            return Severity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("severity", "Choose one of CRITICAL, IMPORTANT, MODERATE or LOW.");
            return null;
        }
    }

    public static PatchType patchType(String raw, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("patchType", "Choose a patch type.");
            return null;
        }
        try {
            return PatchType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("patchType", "Choose one of SECURITY, BUGFIX or ENHANCEMENT.");
            return null;
        }
    }

    public static PatchStatus patchStatus(String raw, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add("status", "Choose a status.");
            return null;
        }
        try {
            return PatchStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add("status", "Choose PENDING or APPLIED.");
            return null;
        }
    }

    public static LocalDate localDate(String raw, String field, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add(field, "Enter a date (YYYY-MM-DD).");
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            errors.add(field, "Use the format YYYY-MM-DD.");
            return null;
        }
    }

    public static LocalDateTime localDateTime(String raw, String field, FieldErrors errors) {
        if (raw == null || raw.isBlank()) {
            errors.add(field, "Enter a date and time.");
            return null;
        }
        String value = raw.trim();
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException ignored) {
            // Fall through to the minute-precision form produced by <input type="datetime-local">.
        }
        try {
            return LocalDateTime.parse(value.length() == 16 ? value + ":00" : value);
        } catch (DateTimeParseException e) {
            errors.add(field, "Use the format YYYY-MM-DDTHH:MM.");
            return null;
        }
    }
}
