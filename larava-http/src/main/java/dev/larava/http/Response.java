package dev.larava.http;

import dev.larava.core.Json;
import dev.larava.view.Inertia;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fluent HTTP response builder supporting JSON, HTML, plain text, redirects, cookies, and Inertia responses.
 */
public final class Response {

    private int status;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private final List<String> setCookies = new ArrayList<>();
    private byte[] body;

    private Response(int status, String contentType, byte[] body) {
        this.status = status;
        if (contentType != null) {
            this.headers.put("Content-Type", contentType);
        }
        this.body = body == null ? new byte[0] : body;
    }

    public static Response ok(Object payload) {
        return json(200, payload);
    }

    public static Response created(Object payload) {
        return json(201, payload);
    }

    public static Response noContent() {
        return new Response(204, null, new byte[0]);
    }

    public static Response json(int status, Object payload) {
        String encoded = Json.encode(payload);
        return new Response(status, "application/json; charset=utf-8", encoded.getBytes(StandardCharsets.UTF_8));
    }

    public static Response html(String html) {
        return html(200, html);
    }

    public static Response html(int status, String html) {
        return new Response(status, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    public static Response text(String text) {
        return text(200, text);
    }

    public static Response text(int status, String text) {
        return new Response(status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
    }

    public static Response redirect(String location) {
        return redirect(location, 302);
    }

    public static Response redirect(String location, int status) {
        return new Response(status, null, new byte[0]).header("Location", location);
    }

    /**
     * Renders an Inertia.js response: returns JSON page object for X-Inertia requests,
     * or an HTML shell with embedded {@code data-page} for initial browser visits.
     */
    public static Response inertia(Request request, String component, Map<String, Object> props, String title) {
        Map<String, Object> page = Inertia.pageObject(component, props, request.path(), "1");
        if (request.isInertia()) {
            return Response.json(200, page)
                    .header(Inertia.HEADER_INERTIA, "true")
                    .header("Vary", Inertia.HEADER_INERTIA);
        }
        return Response.html(200, Inertia.htmlShell(title, page));
    }

    public Response status(int status) {
        this.status = status;
        return this;
    }

    public Response header(String name, String value) {
        this.headers.put(name, value);
        return this;
    }

    public Response cookie(String name, String value, int maxAgeSeconds, boolean httpOnly) {
        StringBuilder sb = new StringBuilder(name).append("=").append(value)
                .append("; Path=/; SameSite=Lax");
        if (maxAgeSeconds >= 0) {
            sb.append("; Max-Age=").append(maxAgeSeconds);
        }
        if (httpOnly) {
            sb.append("; HttpOnly");
        }
        this.setCookies.add(sb.toString());
        return this;
    }

    public int status() {
        return status;
    }

    public Map<String, String> headers() {
        return Collections.unmodifiableMap(headers);
    }

    public String header(String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    public List<String> setCookies() {
        return Collections.unmodifiableList(setCookies);
    }

    public byte[] body() {
        return body;
    }

    public String bodyAsString() {
        return new String(body, StandardCharsets.UTF_8);
    }
}
