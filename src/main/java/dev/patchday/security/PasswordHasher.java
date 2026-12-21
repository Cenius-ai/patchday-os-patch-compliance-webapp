package dev.patchday.security;

import at.favre.lib.crypto.bcrypt.BCrypt;
import jakarta.inject.Singleton;

/** BCrypt hashing and verification — the only place a password is ever turned into stored bytes. */
@Singleton
public class PasswordHasher {

    private static final int COST = 12;

    public String hash(String rawPassword) {
        return BCrypt.withDefaults().hashToString(COST, rawPassword.toCharArray());
    }

    public boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }
        return BCrypt.verifyer().verify(rawPassword.toCharArray(), storedHash).verified;
    }
}
