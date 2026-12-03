package dev.larava.http;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side HTTP session supporting persistent values and one-time flash data.
 */
public final class Session {

    private final String id;
    private final Map<String, Object> data = new ConcurrentHashMap<>();
    private final Map<String, Object> flash = new ConcurrentHashMap<>();

    public Session(String id) {
        this.id = id;
    }

    public static Session create() {
        return new Session(UUID.randomUUID().toString().replace("-", ""));
    }

    public String id() {
        return id;
    }

    public Session put(String key, Object value) {
        if (value == null) {
            data.remove(key);
        } else {
            data.put(key, value);
        }
        return this;
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String key, Class<T> type) {
        Object val = data.get(key);
        return val == null ? Optional.empty() : Optional.of(type.cast(val));
    }

    public Object get(String key) {
        return data.get(key);
    }

    public boolean has(String key) {
        return data.containsKey(key);
    }

    public void forget(String key) {
        data.remove(key);
    }

    public void flush() {
        data.clear();
        flash.clear();
    }

    public Session flash(String key, Object value) {
        flash.put(key, value);
        return this;
    }

    public Object pullFlash(String key) {
        return flash.remove(key);
    }
}
