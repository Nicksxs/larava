package dev.larava.http;

import dev.larava.cache.MemoryCacheStore;
import dev.larava.cache.RateLimiter;
import dev.larava.http.middleware.CorsMiddleware;
import dev.larava.http.middleware.RateLimitMiddleware;
import dev.larava.http.middleware.SessionMiddleware;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HttpTest {

    @Test
    void liveVirtualThreadServerHandlesRoutingValidationAndMiddleware() throws Exception {
        Router router = new Router();
        router.use(new CorsMiddleware());
        MemorySessionStore sessionStore = new MemorySessionStore();

        router.web(List.of(new SessionMiddleware(sessionStore)), web -> {
            web.get("/hello/{name}", req -> Response.html("<h1>Hello " + req.param("name") + "</h1>"))
                    .name("hello.show");
        });

        RateLimiter limiter = new RateLimiter(new MemoryCacheStore());
        router.api(List.of(new RateLimitMiddleware(limiter, 2, Duration.ofMinutes(1))), api -> {
            api.post("/users", req -> {
                Map<String, Object> data = req.validate(Map.of(
                        "name", "required|min:2",
                        "email", "required|email"
                ));
                return Response.created(Map.of("user", data));
            });
        });

        assertEquals("/hello/World", router.url("hello.show", Map.of("name", "World")));

        try (LaravaServer server = new LaravaServer(router, "127.0.0.1", 0).start()) {
            int port = server.actualPort();
            HttpClient client = HttpClient.newHttpClient();

            HttpResponse<String> htmlRes = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/hello/Larava")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, htmlRes.statusCode());
            assertEquals("<h1>Hello Larava</h1>", htmlRes.body());
            assertEquals("*", htmlRes.headers().firstValue("Access-Control-Allow-Origin").orElse(""));

            // Validation failure -> 422
            HttpResponse<String> invalidRes = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/users"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"A\",\"email\":\"bad\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(422, invalidRes.statusCode());
            assertTrue(invalidRes.body().contains("errors"));

            // Valid request -> 201
            HttpResponse<String> validRes = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/users"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Alice\",\"email\":\"alice@larava.dev\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(201, validRes.statusCode());
            assertTrue(validRes.body().contains("alice@larava.dev"));

            // 3rd request hits rate limit -> 429
            HttpResponse<String> throttledRes = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/users"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Bob\",\"email\":\"bob@larava.dev\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(429, throttledRes.statusCode());
        }
    }
}
