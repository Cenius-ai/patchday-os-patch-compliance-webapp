package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Assign an erratum to a host. */
@Serdeable
public record AssignmentRequest(Long errataId) {
}
