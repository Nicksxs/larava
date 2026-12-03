package dev.larava.cache;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory cache store with TTL expiration.
 */
public final class MemoryCacheStore implements CacheStore {

    private record Entry(Object value, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return expiresAt != null && !now.isBefore(expiresAt);
        }
    }

    private final ConcurrentHashMap<String, Entry> store = new ConcurrentHashMap<>();
    private final Clock clock;

    public MemoryCacheStore() {
        this(Clock.systemUTC());
    }

    public MemoryCacheStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        Entry entry = store.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.isExpired(clock.instant())) {
            store.remove(key, entry);
            return Optional.empty();
        }
        return Optional.of(type.cast(entry.value()));
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        Instant expiresAt = ttl == null ? null : clock.instant().plus(ttl);
        store.put(key, new Entry(value, expiresAt));
    }

    @Override
    public long increment(String key, long delta, Duration ttl) {
        Entry updated = store.compute(key, (k, existing) -> {
            Instant now = clock.instant();
            long current = 0L;
            Instant expiresAt = ttl == null ? null : now.plus(ttl);
            if (existing != null && !existing.isExpired(now) && existing.value() instanceof Number n) {
                current = n.longValue();
                expiresAt = existing.expiresAt();
            }
            return new Entry(current + delta, expiresAt);
        });
        return ((Number) updated.value()).longValue();
    }

    @Override
    public boolean has(String key) {
        Entry entry = store.get(key);
        if (entry == null) {
            return false;
        }
        if (entry.isExpired(clock.instant())) {
            store.remove(key, entry);
            return false;
        }
        return true;
    }

    @Override
    public void forget(String key) {
        store.remove(key);
    }

    @Override
    public void flush() {
        store.clear();
    }
}
