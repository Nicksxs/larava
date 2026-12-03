package dev.larava.testing;

import dev.larava.auth.AuthMiddleware;
import dev.larava.auth.AuthUser;
import dev.larava.auth.JwtTokenManager;
import dev.larava.http.Response;
import dev.larava.http.Router;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

class TestingTest {

    @Test
    void testClientSupportsActingAsAndFluentAssertions() {
        JwtTokenManager jwt = new JwtTokenManager("test-secret-key-for-larava-testing");
        Router router = new Router();
        router.api(List.of(new AuthMiddleware(jwt, id -> Optional.empty())), api -> {
            api.get("/me", req -> Response.ok(Map.of("email", AuthMiddleware.requireUser(req).authIdentifier())));
        });

        TestClient client = TestClient.of(router);
        client.get("/api/me").assertUnauthorized();

        client.actingAs(new AuthUser("1", "alice@larava.dev", "Alice"))
                .get("/api/me")
                .assertOk()
                .assertJsonPath("email", "alice@larava.dev");
    }
}
