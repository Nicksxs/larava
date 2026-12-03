package dev.larava.testing;

import dev.larava.auth.AuthMiddleware;
import dev.larava.auth.Authenticatable;
import dev.larava.core.Json;
import dev.larava.http.HttpMethod;
import dev.larava.http.Request;
import dev.larava.http.Router;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Zero-overhead in-process HTTP test client dispatching directly through a Larava {@link Router}.
 */
public final class TestClient {

    private final Router router;
    private final Map<String, String> defaultHeaders = new LinkedHashMap<>();
    private Authenticatable actingUser;

    public TestClient(Router router) {
        this.router = router;
    }

    public static TestClient of(Router router) {
        return new TestClient(router);
    }

    public TestClient withHeader(String name, String value) {
        defaultHeaders.put(name, value);
        return this;
    }

    public TestClient withBearerToken(String token) {
        return withHeader("Authorization", "Bearer " + token);
    }

    public TestClient actingAs(Authenticatable user) {
        this.actingUser = user;
        return this;
    }

    public TestClient asGuest() {
        this.actingUser = null;
        this.defaultHeaders.remove("Authorization");
        return this;
    }

    public TestResponse get(String uri) {
        return send(HttpMethod.GET, uri, null);
    }

    public TestResponse postJson(String uri, Object body) {
        return send(HttpMethod.POST, uri, body);
    }

    public TestResponse putJson(String uri, Object body) {
        return send(HttpMethod.PUT, uri, body);
    }

    public TestResponse patchJson(String uri, Object body) {
        return send(HttpMethod.PATCH, uri, body);
    }

    public TestResponse delete(String uri) {
        return send(HttpMethod.DELETE, uri, null);
    }

    private TestResponse send(HttpMethod method, String uri, Object jsonBody) {
        String path = uri;
        Map<String, String> query = Map.of();
        int qIdx = uri.indexOf('?');
        if (qIdx >= 0) {
            path = uri.substring(0, qIdx);
            query = Request.parseQueryString(uri.substring(qIdx + 1));
        }

        Map<String, String> headers = new LinkedHashMap<>(defaultHeaders);
        byte[] bytes = new byte[0];
        if (jsonBody != null) {
            headers.putIfAbsent("Content-Type", "application/json");
            headers.putIfAbsent("Accept", "application/json");
            bytes = Json.encode(jsonBody).getBytes(StandardCharsets.UTF_8);
        }

        Request req = new Request(method, path, query, headers, bytes, "127.0.0.1");
        if (actingUser != null) {
            req.setAttribute(AuthMiddleware.AUTH_USER_ATTR, actingUser);
        }
        return new TestResponse(router.dispatch(req));
    }
}
