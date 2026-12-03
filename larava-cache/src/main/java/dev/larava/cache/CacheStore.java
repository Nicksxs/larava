package dev.larava.cache;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Laravel-inspired cache store contract.
 */
public interface CacheStore {

    <T> Optional<T> get(String key, Class<T> type);

    void put(String key, Object value, Duration ttl);

    default void putForever(String key, Object value) {
        put(key, value, null);
    }

    default boolean add(String key, Object value, Duration ttl) {
        if (has(key)) {
            return false;
        }
        put(key, value, ttl);
        return true;
    }

    default <T> T remember(String key, Duration ttl, Class<T> type, Supplier<T> loader) {
        Optional<T> cached = get(key, type);
        if (cached.isPresent()) {
            return cached.get();
        }
        T computed = loader.get();
        if (computed != null) {
            put(key, computed, ttl);
        }
        return computed;
    }

    long increment(String key, long delta, Duration ttl);

    boolean has(String key);

    void forget(String key);

    void flush();
}
