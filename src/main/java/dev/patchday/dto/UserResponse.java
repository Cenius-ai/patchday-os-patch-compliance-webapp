package dev.patchday.dto;

import io.micronaut.serde.annotation.Serdeable;

import dev.patchday.domain.AppUser;

/** The signed-in operator, as returned by /api/auth/me and /api/auth/login. */
@Serdeable
public record UserResponse(Long id, String email, String displayName, String role) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
