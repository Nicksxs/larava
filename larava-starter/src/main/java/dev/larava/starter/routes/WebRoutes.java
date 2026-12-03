package dev.larava.starter.routes;

import dev.larava.http.Response;
import dev.larava.http.Router;
import dev.larava.http.SessionStore;
import dev.larava.http.middleware.SessionMiddleware;
import dev.larava.starter.models.PostRepository;
import dev.larava.view.BladeEngine;

import java.util.List;
import java.util.Map;

/**
 * Browser-facing web routes (mirrors {@code routes/web} in Laravel PHP, Rust, and Go).
 */
public final class WebRoutes {

    private WebRoutes() {
    }

    public static void register(Router router, BladeEngine blade, SessionStore sessionStore, PostRepository posts) {
        router.web(List.of(new SessionMiddleware(sessionStore)), web -> {
            web.get("/", req -> Response.html(blade.render("home", Map.of(
                    "appName", "Larava",
                    "tagline", "The Laravel-inspired Full-Stack Framework for Java 21+",
                    "posts", posts.all()
            )))).name("home");

            web.get("/dashboard", req -> Response.inertia(
                    req,
                    "Dashboard",
                    Map.of("postCount", posts.count()),
                    "Dashboard - Larava"
            )).name("dashboard");
        });
    }
}
