package dev.larava.starter;

import dev.larava.db.Database;
import dev.larava.http.LaravaServer;
import dev.larava.mail.ArrayMailer;
import dev.larava.queue.SyncQueue;
import dev.larava.testing.TestClient;
import dev.larava.testing.TestResponse;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StarterIntegrationTest {

    @Test
    void fullStackLifecycleAuthCrudAuthorizationViewsAndInertia() throws Exception {
        ArrayMailer mailer = new ArrayMailer();
        try (StarterApp starter = new StarterApp(Database.sqliteMemory(), new SyncQueue(), mailer)) {
            starter.migrator().migrate();
            TestClient client = TestClient.of(starter.router());

            // 1. Health check
            client.get("/api/health")
                    .assertOk()
                    .assertJsonPath("status", "ok")
                    .assertJsonPath("framework", "Larava");

            // 2. Register Alice (validation error first)
            client.postJson("/api/auth/register", Map.of("name", "A", "email", "bad", "password", "123"))
                    .assertUnprocessable()
                    .assertJsonHas("errors.email")
                    .assertJsonHas("errors.password");

            TestResponse regAlice = client.postJson("/api/auth/register", Map.of(
                    "name", "Alice",
                    "email", "alice@larava.dev",
                    "password", "secret123",
                    "password_confirmation", "secret123"
            )).assertCreated().assertJsonHas("token");
            String aliceToken = regAlice.jsonPath("token").asText();
            assertTrue(mailer.hasSentTo("alice@larava.dev"), "Welcome email job should have run");

            // 3. Register Bob
            String bobToken = client.postJson("/api/auth/register", Map.of(
                    "name", "Bob",
                    "email", "bob@larava.dev",
                    "password", "secret123",
                    "password_confirmation", "secret123"
            )).assertCreated().jsonPath("token").asText();

            // 4. Authenticated /me
            client.withBearerToken(aliceToken)
                    .get("/api/auth/me")
                    .assertOk()
                    .assertJsonPath("email", "alice@larava.dev");

            // 5. Alice creates a post
            long postId = client.withBearerToken(aliceToken)
                    .postJson("/api/posts", Map.of(
                            "title", "Introducing Larava for Java 21",
                            "body", "Laravel DX meets Java 21 Virtual Threads!"
                    ))
                    .assertCreated()
                    .assertJsonPath("data.title", "Introducing Larava for Java 21")
                    .jsonPath("data.id").asLong();

            // 6. Public read & paginated index
            client.asGuest()
                    .get("/api/posts/" + postId)
                    .assertOk()
                    .assertJsonPath("data.title", "Introducing Larava for Java 21");

            client.asGuest()
                    .get("/api/posts?page=1&per_page=10")
                    .assertOk()
                    .assertJsonPath("total", 1);

            // 7. Bob cannot update or delete Alice's post (Gate 403)
            client.withBearerToken(bobToken)
                    .putJson("/api/posts/" + postId, Map.of("title", "Hacked", "body", "Unauthorized edit"))
                    .assertForbidden();
            client.withBearerToken(bobToken)
                    .delete("/api/posts/" + postId)
                    .assertForbidden();

            // 8. Blade web page renders created post
            client.asGuest()
                    .get("/")
                    .assertOk()
                    .assertSee("Larava")
                    .assertSee("Introducing Larava for Java 21");

            // 9. Inertia.js protocol (HTML vs X-Inertia JSON)
            client.asGuest()
                    .get("/dashboard")
                    .assertOk()
                    .assertSee("data-page=");

            client.asGuest()
                    .withHeader("X-Inertia", "true")
                    .get("/dashboard")
                    .assertOk()
                    .assertHeader("X-Inertia", "true")
                    .assertJsonPath("component", "Dashboard")
                    .assertJsonPath("props.postCount", 1);

            // 10. Alice updates and deletes her own post
            client.asGuest().withBearerToken(aliceToken)
                    .putJson("/api/posts/" + postId, Map.of("title", "Updated Title", "body", "Updated body content"))
                    .assertOk()
                    .assertJsonPath("data.title", "Updated Title");

            client.withBearerToken(aliceToken)
                    .delete("/api/posts/" + postId)
                    .assertNoContent();

            // 11. Live Virtual Thread HTTP server smoke test
            try (LaravaServer server = starter.serve(0)) {
                HttpClient http = HttpClient.newHttpClient();
                HttpResponse<String> live = http.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.actualPort() + "/api/health"))
                                .GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(200, live.statusCode());
                assertTrue(live.body().contains("\"framework\":\"Larava\""));
            }
        }
    }
}
