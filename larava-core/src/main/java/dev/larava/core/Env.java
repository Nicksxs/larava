package dev.larava.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads environment variables from {@code .env} files with fallback to {@link System#getenv()}
 * and system properties.
 */
public final class Env {

    private final Map<String, String> values;
    private final boolean systemOverrides;

    public Env(Map<String, String> values) {
        this(values, false);
    }

    private Env(Map<String, String> values, boolean systemOverrides) {
        this.values = new LinkedHashMap<>(values);
        this.systemOverrides = systemOverrides;
    }

    public static Env empty() {
        return new Env(Map.of(), true);
    }

    public static Env load(Path dotEnvPath) {
        if (dotEnvPath == null || !Files.exists(dotEnvPath)) {
            return empty();
        }
        try {
            List<String> lines = Files.readAllLines(dotEnvPath, StandardCharsets.UTF_8);
            return new Env(parse(lines).values, true);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read .env file: " + dotEnvPath, e);
        }
    }

    public static Env parse(List<String> lines) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring(7).trim();
            }
            int idx = line.indexOf('=');
            if (idx <= 0) {
                continue;
            }
            String key = line.substring(0, idx).trim();
            String val = line.substring(idx + 1).trim();
            val = unquote(val);
            map.put(key, val);
        }
        return new Env(map);
    }

    private static String unquote(String val) {
        if (val.length() >= 2) {
            char first = val.charAt(0);
            char last = val.charAt(val.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return val.substring(1, val.length() - 1);
            }
        }
        int commentIdx = val.indexOf(" #");
        if (commentIdx >= 0) {
            return val.substring(0, commentIdx).trim();
        }
        return val;
    }

    public String get(String key) {
        if (!systemOverrides && values.containsKey(key)) {
            return values.get(key);
        }
        String prop = System.getProperty(key);
        if (prop != null) {
            return prop;
        }
        String sys = System.getenv(key);
        if (sys != null) {
            return sys;
        }
        return values.get(key);
    }

    public String get(String key, String defaultValue) {
        String val = get(key);
        return (val == null || val.isEmpty()) ? defaultValue : val;
    }

    public String require(String key) {
        String val = get(key);
        if (val == null || val.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return val;
    }

    public int getInt(String key, int defaultValue) {
        String val = get(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(val.trim());
    }

    public boolean getBool(String key, boolean defaultValue) {
        String val = get(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        return switch (val.trim().toLowerCase()) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> defaultValue;
        };
    }

    public Map<String, String> all() {
        return Collections.unmodifiableMap(values);
    }
}
