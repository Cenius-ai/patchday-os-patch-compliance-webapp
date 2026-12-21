package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** One bar of the pending-patch severity breakdown. */
@Serdeable
public record SeverityCount(String severity, long count) {
}
