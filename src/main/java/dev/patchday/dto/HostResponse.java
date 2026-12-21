package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/** A host row as shown in the inventory table and the host detail header. */
@Serdeable
public record HostResponse(Long id,
                           String hostname,
                           String osFamily,
                           String osVersion,
                           String environment,
                           Long hostGroupId,
                           String hostGroupName,
                           long pendingCount,
                           long appliedCount,
                           Instant updatedAt) {
}
