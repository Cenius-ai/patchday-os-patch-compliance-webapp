package dev.patchday.security;

/** The identity carried by a verified session token. */
public record SessionUser(Long id, String email, String displayName, String role) {
}
