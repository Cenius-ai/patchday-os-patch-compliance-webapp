package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Flip a patch assignment between PENDING and APPLIED. */
@Serdeable
public record AssignmentStatusRequest(String status) {
}
