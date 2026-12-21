package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** A host ranked by how many pending critical errata it carries. */
@Serdeable
public record WorstHost(Long hostId, String hostname, String hostGroupName, String osFamily, long pendingCritical) {
}
