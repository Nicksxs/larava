package dev.larava.starter.routes;

import dev.larava.auth.AuthMiddleware;
import dev.larava.http.Response;
import dev.larava.http.Router;
import dev.larava.starter.controllers.AuthController;
import dev.larava.starter.controllers.PostController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Stateless API routes under {@code /api} (mirrors {@code routes/api} in Laravel PHP, Rust, and Go).
 */
public final class ApiRoutes {

    private ApiRoutes() {
    }

    public static void register(Router router,
                                AuthController authController,
                                PostController postController,
                                AuthMiddleware authMiddleware) {
        router.api(api -> {
            api.get("/health", req -> Response.ok(Map.of(
                    "status", "ok",
                    "framework", "Larava",
                    "java", Runtime.version().toString(),
                    "timestamp", Instant.now().toString()
            ))).name("api.health");

            api.post("/auth/register", authController::register).name("api.auth.register");
            api.post("/auth/login", authController::login).name("api.auth.login");

            api.get("/posts", postController::index).name("api.posts.index");
            api.get("/posts/{id}", postController::show).name("api.posts.show");

            api.group("", List.of(authMiddleware), authed -> {
                authed.get("/auth/me", authController::me).name("api.auth.me");
                authed.post("/posts", postController::store).name("api.posts.store");
                authed.put("/posts/{id}", postController::update).name("api.posts.update");
                authed.delete("/posts/{id}", postController::destroy).name("api.posts.destroy");
            });
        });
    }
}
