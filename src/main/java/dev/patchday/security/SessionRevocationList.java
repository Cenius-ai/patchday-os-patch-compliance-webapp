package dev.patchday.security;

import jakarta.inject.Singleton;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A short-lived deny-list so "Sign out" invalidates the session on the server instead of only
 * clearing the browser cookie. Tokens are stored as SHA-256 fingerprints, and entries drop out
 * once the token would have expired anyway.
 */
@Singleton
public class SessionRevocationList {

    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    public void revoke(String token, Instant expiresAt) {
        if (token == null || token.isBlank()) {
            return;
        }
        purgeExpired();
        revoked.put(fingerprint(token), expiresAt);
    }

    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Instant expiry = revoked.get(fingerprint(token));
        if (expiry == null) {
            return false;
        }
        if (expiry.isBefore(Instant.now())) {
            revoked.remove(fingerprint(token));
            return false;
        }
        return true;
    }

    private void purgeExpired() {
        if (revoked.size() < 256) {
            return;
        }
        Instant now = Instant.now();
        revoked.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }

    private static String fingerprint(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required to fingerprint sessions", e);
        }
    }
}
