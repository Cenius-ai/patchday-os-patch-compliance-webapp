package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/** One host affected by an erratum. */
@Serdeable
public record AffectedHost(Long hostId, String hostname, String hostGroupName, String status, Instant appliedAt) {
}
