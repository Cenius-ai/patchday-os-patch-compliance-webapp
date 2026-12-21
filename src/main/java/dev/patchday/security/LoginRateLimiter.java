package dev.patchday.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.inject.Singleton;

/**
 * A windowed, in-process throttle for sign-in attempts. One process, one H2 file — an in-memory
 * counter is the correct scope here (and it keeps the sandbox free of Redis).
 */
@Singleton
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS_PER_WINDOW = 10;
    private static final Duration WINDOW = Duration.ofMinutes(5);

    private record Bucket(Instant windowStart, int count) {
    }

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public boolean allow(String key) {
        Instant now = Instant.now();
        Bucket updated = buckets.compute(key, (ignored, existing) -> {
            if (existing == null || Duration.between(existing.windowStart(), now).compareTo(WINDOW) > 0) {
                return new Bucket(now, 1);
            }
            return new Bucket(existing.windowStart(), existing.count() + 1);
        });
        if (buckets.size() > 5_000) {
            buckets.clear();
        }
        return updated.count() <= MAX_ATTEMPTS_PER_WINDOW;
    }

    public void reset(String key) {
        buckets.remove(key);
    }
}
