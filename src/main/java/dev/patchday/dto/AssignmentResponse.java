package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/** One erratum assigned to one host. */
@Serdeable
public record AssignmentResponse(Long id,
                                 Long hostId,
                                 String hostname,
                                 Long errataId,
                                 String advisoryId,
                                 String title,
                                 String synopsis,
                                 String severity,
                                 String patchType,
                                 String status,
                                 Instant assignedAt,
                                 Instant appliedAt) {
}
