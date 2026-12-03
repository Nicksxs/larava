package dev.larava.core;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hierarchical dot-notation configuration repository (e.g. {@code app.name}, {@code db.url}).
 */
public final class Config {

    private final Map<String, Object> items = new ConcurrentHashMap<>();

    public Config set(String key, Object value) {
        if (value == null) {
            items.remove(key);
        } else {
            items.put(key, value);
        }
        return this;
    }

    public boolean has(String key) {
        return items.containsKey(key);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key, T defaultValue) {
        Object val = items.get(key);
        if (val == null) {
            return defaultValue;
        }
        return (T) val;
    }

    public String getString(String key, String defaultValue) {
        Object val = items.get(key);
        return val == null ? defaultValue : String.valueOf(val);
    }

    public int getInt(String key, int defaultValue) {
        Object val = items.get(key);
        if (val == null) {
            return defaultValue;
        }
        if (val instanceof Number n) {
            return n.intValue();
        }
        return Integer.parseInt(String.valueOf(val).trim());
    }

    public boolean getBool(String key, boolean defaultValue) {
        Object val = items.get(key);
        if (val == null) {
            return defaultValue;
        }
        if (val instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(val).trim());
    }

    public Map<String, Object> all() {
        return Collections.unmodifiableMap(items);
    }
}
