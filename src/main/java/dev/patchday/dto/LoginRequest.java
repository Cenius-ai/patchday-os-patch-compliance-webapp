package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

/** Sign-in payload. */
@Serdeable
public record LoginRequest(String email, String password) {
}
