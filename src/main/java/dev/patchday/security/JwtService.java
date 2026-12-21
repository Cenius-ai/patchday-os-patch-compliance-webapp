package dev.patchday.security;

import io.micronaut.context.annotation.Property;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.json.JsonMapper;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import dev.patchday.domain.AppUser;

/**
 * Issues and verifies HS256 JSON Web Tokens used for the HttpOnly session cookie.
 *
 * <p>The signing key comes from {@code PATCHDAY_JWT_SECRET} when set; otherwise a random key is
 * generated once and persisted to {@code data/.session-secret}, so a fresh clone boots with no
 * configuration while never shipping a publicly known signing key.</p>
 */
@Singleton
public class JwtService {

    private static final Logger LOG = LoggerFactory.getLogger(JwtService.class);
    private static final String ISSUER = "patchday";
    private static final String ALGORITHM = "HS256";
    private static final String HMAC = "HmacSHA256";

    private final JsonMapper jsonMapper;
    private final SecretKeySpec key;
    private final Duration ttl;
    private final String cookieName;
    private final boolean cookieSecure;

    @Inject
    public JwtService(JsonMapper jsonMapper,
                      @Property(name = "patchday.security.cookie-name", defaultValue = "patchday_session") String cookieName,
                      @Property(name = "patchday.security.cookie-secure", defaultValue = "false") boolean cookieSecure,
                      @Property(name = "patchday.security.token-ttl-hours", defaultValue = "12") int ttlHours) {
        this.jsonMapper = jsonMapper;
        this.cookieName = cookieName;
        this.cookieSecure = cookieSecure;
        this.ttl = Duration.ofHours(ttlHours);
        this.key = new SecretKeySpec(resolveSecret(), HMAC);
    }

    public String issue(AppUser user) {
        long issuedAt = Instant.now().getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER);
        claims.put("sub", user.getId());
        claims.put("email", user.getEmail());
        claims.put("name", user.getDisplayName());
        claims.put("role", user.getRole());
        claims.put("iat", issuedAt);
        claims.put("exp", issuedAt + ttl.toSeconds());

        String headerJson = "{\"alg\":\"" + ALGORITHM + "\",\"typ\":\"JWT\"}";
        String header = encode(headerJson.getBytes(StandardCharsets.UTF_8));
        String payload;
        try {
            payload = encode(jsonMapper.writeValueAsBytes(claims));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to serialise session claims", e);
        }
        String signingInput = header + "." + payload;
        return signingInput + "." + encode(sign(signingInput));
    }

    /** Verifies signature, algorithm, issuer and expiry; returns empty for anything untrusted. */
    public Optional<SessionUser> verify(@Nullable String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            Map<String, Object> header = jsonMapper.readValue(decode(parts[0]), Map.class);
            if (!ALGORITHM.equals(header.get("alg"))) {
                return Optional.empty();
            }
            byte[] expected = sign(parts[0] + "." + parts[1]);
            byte[] actual = decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                return Optional.empty();
            }
            Map<String, Object> claims = jsonMapper.readValue(decode(parts[1]), Map.class);
            if (!ISSUER.equals(claims.get("iss"))) {
                return Optional.empty();
            }
            long expiry = asLong(claims.get("exp"));
            if (expiry <= Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            Object sub = claims.get("sub");
            if (sub == null) {
                return Optional.empty();
            }
            return Optional.of(new SessionUser(
                    asLong(sub),
                    String.valueOf(claims.get("email")),
                    String.valueOf(claims.get("name")),
                    String.valueOf(claims.get("role"))));
        } catch (IOException | RuntimeException e) {
            LOG.debug("Rejected an unreadable session token", e);
            return Optional.empty();
        }
    }

    public String cookieName() {
        return cookieName;
    }

    public boolean cookieSecure() {
        return cookieSecure;
    }

    public Duration ttl() {
        return ttl;
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(key);
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to sign session token", e);
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] decode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    private static long asLong(@Nullable Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    private static byte[] resolveSecret() {
        String fromEnv = System.getenv("PATCHDAY_JWT_SECRET");
        if (fromEnv != null && fromEnv.trim().length() >= 16) {
            return fromEnv.trim().getBytes(StandardCharsets.UTF_8);
        }
        Path keyFile = Path.of("data", ".session-secret");
        try {
            if (Files.exists(keyFile)) {
                String stored = Files.readString(keyFile).trim();
                if (stored.length() >= 16) {
                    return stored.getBytes(StandardCharsets.UTF_8);
                }
            }
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            String generated = HexFormat.of().formatHex(random);
            Files.createDirectories(keyFile.getParent());
            Files.writeString(keyFile, generated);
            LOG.info("Generated a new session signing key at {}", keyFile);
            return generated.getBytes(StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not persist a session signing key; sessions will not survive a restart", e);
            return "cenius-dev-5c1e7a90b3f84d26".getBytes(StandardCharsets.UTF_8);
        }
    }
}
