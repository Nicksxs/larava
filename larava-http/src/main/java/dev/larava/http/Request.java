package dev.larava.http;

import dev.larava.core.Json;
import dev.larava.validation.Validator;
import dev.larava.view.Inertia;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable-core HTTP request with ergonomic Laravel-style input, validation, header, cookie,
 * path parameter, session, and attribute helpers.
 */
public final class Request {

    private final HttpMethod method;
    private final String path;
    private final Map<String, String> queryParams;
    private final Map<String, String> headers;
    private final Map<String, String> cookies;
    private final byte[] rawBody;
    private final String remoteAddress;

    private Map<String, String> pathParams = Map.of();
    private final Map<String, Object> attributes = new HashMap<>();
    private Session session;
    private Map<String, Object> parsedInput;

    public Request(HttpMethod method,
                   String path,
                   Map<String, String> queryParams,
                   Map<String, String> headers,
                   byte[] rawBody,
                   String remoteAddress) {
        this.method = method;
        this.path = normalizePath(path);
        this.queryParams = queryParams == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(queryParams));
        Map<String, String> lowerHeaders = new LinkedHashMap<>();
        if (headers != null) {
            headers.forEach((k, v) -> lowerHeaders.put(k.toLowerCase(), v));
        }
        this.headers = Collections.unmodifiableMap(lowerHeaders);
        this.cookies = parseCookies(this.headers.get("cookie"));
        this.rawBody = rawBody == null ? new byte[0] : rawBody;
        this.remoteAddress = remoteAddress == null ? "127.0.0.1" : remoteAddress;
    }

    public static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        String p = path.startsWith("/") ? path : "/" + path;
        if (p.length() > 1 && p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }

    private static Map<String, String> parseCookies(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (String pair : cookieHeader.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                result.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public static Map<String, String> parseQueryString(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                result.put(k, v);
            } else {
                result.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return result;
    }

    public HttpMethod method() {
        return method;
    }

    public String path() {
        return path;
    }

    public String remoteAddress() {
        return remoteAddress;
    }

    public Map<String, String> queryParams() {
        return queryParams;
    }

    public String query(String key) {
        return queryParams.get(key);
    }

    public String query(String key, String defaultValue) {
        return queryParams.getOrDefault(key, defaultValue);
    }

    public int queryInt(String key, int defaultValue) {
        String val = queryParams.get(key);
        if (val == null || val.isBlank()) return defaultValue;
        return Integer.parseInt(val.trim());
    }

    void setPathParams(Map<String, String> params) {
        this.pathParams = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    public Map<String, String> pathParams() {
        return pathParams;
    }

    public String param(String key) {
        return pathParams.get(key);
    }

    public long paramLong(String key) {
        String val = pathParams.get(key);
        if (val == null) {
            throw HttpException.badRequest("Missing path parameter: " + key);
        }
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            throw HttpException.badRequest("Invalid numeric path parameter: " + key);
        }
    }

    public Map<String, String> headers() {
        return headers;
    }

    public String header(String name) {
        return headers.get(name.toLowerCase());
    }

    public String header(String name, String defaultValue) {
        return headers.getOrDefault(name.toLowerCase(), defaultValue);
    }

    public Map<String, String> cookies() {
        return cookies;
    }

    public String cookie(String name) {
        return cookies.get(name);
    }

    public Optional<String> bearerToken() {
        String auth = header("authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return Optional.of(auth.substring(7).trim());
        }
        return Optional.empty();
    }

    public byte[] rawBody() {
        return rawBody;
    }

    public String bodyAsString() {
        return new String(rawBody, StandardCharsets.UTF_8);
    }

    public <T> T json(Class<T> type) {
        return Json.decode(bodyAsString(), type);
    }

    /**
     * Merged input map from query parameters plus JSON or form-urlencoded body.
     */
    public Map<String, Object> all() {
        if (parsedInput == null) {
            Map<String, Object> merged = new LinkedHashMap<>(queryParams);
            String body = bodyAsString().trim();
            String contentType = header("content-type", "").toLowerCase();
            if (!body.isEmpty()) {
                if (contentType.contains("application/json") || body.startsWith("{")) {
                    merged.putAll(Json.decodeMap(body));
                } else if (contentType.contains("application/x-www-form-urlencoded")) {
                    merged.putAll(parseQueryString(body));
                }
            }
            parsedInput = Collections.unmodifiableMap(merged);
        }
        return parsedInput;
    }

    public Object input(String key) {
        return all().get(key);
    }

    public String inputString(String key) {
        Object v = all().get(key);
        return v == null ? null : String.valueOf(v);
    }

    public String inputString(String key, String defaultValue) {
        Object v = all().get(key);
        return v == null ? defaultValue : String.valueOf(v);
    }

    /**
     * Validates merged request input using Laravel-style rule strings, throwing
     * {@link dev.larava.validation.ValidationException} on failure.
     */
    public Map<String, Object> validate(Map<String, String> rules) {
        return Validator.make(all(), rules).validate();
    }

    public boolean wantsJson() {
        String accept = header("accept", "");
        String contentType = header("content-type", "");
        return accept.contains("application/json")
                || contentType.contains("application/json")
                || path.startsWith("/api/");
    }

    public boolean isInertia() {
        return "true".equalsIgnoreCase(header(Inertia.HEADER_INERTIA));
    }

    public void setAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> attribute(String key, Class<T> type) {
        Object val = attributes.get(key);
        return val == null ? Optional.empty() : Optional.of(type.cast(val));
    }

    public Object attribute(String key) {
        return attributes.get(key);
    }

    public Session session() {
        return session;
    }

    public void setSession(Session session) {
        this.session = session;
    }
}
