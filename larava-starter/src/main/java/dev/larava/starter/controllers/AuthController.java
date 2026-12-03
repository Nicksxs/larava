package dev.larava.starter.controllers;

import dev.larava.auth.AuthMiddleware;
import dev.larava.auth.Authenticatable;
import dev.larava.auth.Hash;
import dev.larava.auth.JwtTokenManager;
import dev.larava.http.HttpException;
import dev.larava.http.Request;
import dev.larava.http.Response;
import dev.larava.mail.MailMessage;
import dev.larava.mail.Mailer;
import dev.larava.queue.Queue;
import dev.larava.starter.models.User;
import dev.larava.starter.models.UserRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AuthController {

    private final UserRepository users;
    private final JwtTokenManager jwt;
    private final Queue queue;
    private final Mailer mailer;

    public AuthController(UserRepository users, JwtTokenManager jwt, Queue queue, Mailer mailer) {
        this.users = users;
        this.jwt = jwt;
        this.queue = queue;
        this.mailer = mailer;
    }

    public Response register(Request request) {
        Map<String, Object> data = request.validate(Map.of(
                "name", "required|string|min:2|max:80",
                "email", "required|email|max:255",
                "password", "required|string|min:6|confirmed"
        ));

        String email = String.valueOf(data.get("email")).toLowerCase();
        if (users.findByEmail(email).isPresent()) {
            throw HttpException.badRequest("An account with this email already exists.");
        }

        String now = Instant.now().toString();
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("name", data.get("name"));
        attrs.put("email", email);
        attrs.put("password_hash", Hash.make(String.valueOf(data.get("password"))));
        attrs.put("role", "user");
        attrs.put("created_at", now);
        attrs.put("updated_at", now);

        long id = users.create(attrs);
        String token = jwt.issue(String.valueOf(id), Duration.ofHours(24), Map.of("email", email));

        // Dispatch welcome email asynchronously via Virtual Thread Queue
        queue.dispatch(() -> mailer.send(MailMessage.create()
                .from("welcome@larava.dev")
                .to(email)
                .subject("Welcome to Larava!")
                .text("Hi " + data.get("name") + ", welcome to Larava for Java 21!")));

        return Response.created(Map.of(
                "token", token,
                "user", Map.of("id", id, "name", data.get("name"), "email", email)
        ));
    }

    public Response login(Request request) {
        Map<String, Object> data = request.validate(Map.of(
                "email", "required|email",
                "password", "required|string"
        ));

        String email = String.valueOf(data.get("email")).toLowerCase();
        User user = users.findByEmail(email)
                .orElseThrow(() -> HttpException.unauthorized("Invalid credentials."));

        if (!Hash.check(String.valueOf(data.get("password")), user.passwordHash())) {
            throw HttpException.unauthorized("Invalid credentials.");
        }

        String token = jwt.issue(user.authId(), Duration.ofHours(24), Map.of("email", user.email()));
        return Response.ok(Map.of(
                "token", token,
                "user", Map.of("id", user.id(), "name", user.name(), "email", user.email())
        ));
    }

    public Response me(Request request) {
        Authenticatable user = AuthMiddleware.requireUser(request);
        return Response.ok(Map.of(
                "id", user.authId(),
                "email", user.authIdentifier(),
                "roles", user.roles()
        ));
    }
}
