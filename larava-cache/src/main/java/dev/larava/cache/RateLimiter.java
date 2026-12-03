package dev.larava.cache;

import java.time.Duration;

/**
 * Fixed-window rate limiter backed by any {@link CacheStore}.
 */
public final class RateLimiter {

    private final CacheStore store;

    public RateLimiter(CacheStore store) {
        this.store = store;
    }

    public boolean tooManyAttempts(String key, int maxAttempts) {
        return attempts(key) >= maxAttempts;
    }

    public long hit(String key, Duration decay) {
        return store.increment("ratelimit:" + key, 1, decay);
    }

    public long attempts(String key) {
        return store.get("ratelimit:" + key, Long.class).orElse(0L);
    }

    public long remaining(String key, int maxAttempts) {
        return Math.max(0, maxAttempts - attempts(key));
    }

    public void clear(String key) {
        store.forget("ratelimit:" + key);
    }
}
