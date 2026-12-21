package dev.patchday.service;

import dev.patchday.domain.AppUser;
import dev.patchday.dto.LoginRequest;
import dev.patchday.dto.UserResponse;
import dev.patchday.error.ApiException;
import dev.patchday.error.FieldErrors;
import dev.patchday.repository.AppUserRepository;
import dev.patchday.security.JwtService;
import dev.patchday.security.LoginRateLimiter;
import dev.patchday.security.PasswordHasher;
import io.micronaut.http.HttpStatus;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Credential verification and session issuing for the sign-in screen. */
@Singleton
public class AuthService {

    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s.]+\\.[^@\\s]{2,}$");
    private static final String INVALID_CREDENTIALS = "Invalid email or password.";

    private final AppUserRepository users;
    private final PasswordHasher hasher;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final String timingDecoyHash;

    public AuthService(AppUserRepository users, PasswordHasher hasher, JwtService jwtService,
                       LoginRateLimiter rateLimiter) {
        this.users = users;
        this.hasher = hasher;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.timingDecoyHash = hasher.hash("patchday-timing-decoy");
    }

    public record LoginResult(String token, UserResponse user) {
    }

    public LoginResult login(LoginRequest request, String clientKey) {
        if (!rateLimiter.allow(clientKey)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many sign-in attempts. Please wait a few minutes and try again.", Map.of());
        }

        String email = request == null ? null : trimToNull(request.email());
        String password = request == null ? null : request.password();
        FieldErrors errors = new FieldErrors();
        errors.require("email", email, "Enter your email address.");
        if (email != null && !EMAIL.matcher(email).matches()) {
            errors.add("email", "Enter a valid email address, for example ops@example.com.");
        }
        errors.require("password", password, "Enter your password.");
        errors.throwIfAny("Check the highlighted fields", "Enter a valid email and password.");

        Optional<AppUser> found = users.findByEmail(email.toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            // Hash anyway so a missing account and a wrong password take the same time.
            hasher.matches(password, timingDecoyHash);
            LOG.info("Rejected sign-in for unknown account");
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }
        AppUser user = found.get();
        if (!hasher.matches(password, user.getPasswordHash())) {
            LOG.info("Rejected sign-in for account id={}", user.getId());
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }
        rateLimiter.reset(clientKey);
        return new LoginResult(jwtService.issue(user), UserResponse.from(user));
    }

    public UserResponse profile(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> ApiException.unauthorized("Your session is no longer valid. Please sign in again."));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
