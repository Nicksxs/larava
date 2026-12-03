package dev.larava.db;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ergonomic, case-insensitive typed database row wrapper.
 */
public final class Row {

    private final Map<String, Object> columns;

    public Row(Map<String, Object> columns) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        columns.forEach((k, v) -> normalized.put(k.toLowerCase(), v));
        this.columns = Collections.unmodifiableMap(normalized);
    }

    public Object get(String column) {
        return columns.get(column.toLowerCase());
    }

    public String getString(String column) {
        Object v = get(column);
        return v == null ? null : String.valueOf(v);
    }

    public Long getLong(String column) {
        Object v = get(column);
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        return Long.parseLong(String.valueOf(v));
    }

    public Integer getInt(String column) {
        Object v = get(column);
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        return Integer.parseInt(String.valueOf(v));
    }

    public Double getDouble(String column) {
        Object v = get(column);
        if (v == null) return null;
        if (v instanceof Number n) return n.doubleValue();
        return Double.parseDouble(String.valueOf(v));
    }

    public Boolean getBoolean(String column) {
        Object v = get(column);
        if (v == null) return null;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        return Boolean.parseBoolean(String.valueOf(v));
    }

    public Map<String, Object> toMap() {
        return columns;
    }

    @Override
    public String toString() {
        return columns.toString();
    }
}
