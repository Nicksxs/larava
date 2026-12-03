package dev.larava.auth;

import dev.larava.http.HttpException;
import dev.larava.http.Middleware;
import dev.larava.http.Request;
import dev.larava.http.Response;

import java.util.Optional;
import java.util.function.Function;

/**
 * Middleware authenticating requests via Bearer JWT tokens or active Sessions.
 */
public final class AuthMiddleware implements Middleware {

    public static final String AUTH_USER_ATTR = "larava.auth.user";

    private final JwtTokenManager jwt;
    private final Function<String, Optional<? extends Authenticatable>> userLoader;

    public AuthMiddleware(JwtTokenManager jwt, Function<String, Optional<? extends Authenticatable>> userLoader) {
        this.jwt = jwt;
        this.userLoader = userLoader;
    }

    @Override
    public Response handle(Request request, Next next) throws Exception {
        // Allow pre-authenticated test requests (e.g. actingAs)
        if (request.attribute(AUTH_USER_ATTR, Authenticatable.class).isPresent()) {
            return next.next(request);
        }

        Optional<String> token = request.bearerToken();
        if (token.isPresent()) {
            Optional<JwtTokenManager.JwtClaims> claims = jwt.verify(token.get());
            if (claims.isPresent()) {
                Optional<? extends Authenticatable> user = userLoader.apply(claims.get().subject());
                if (user.isPresent()) {
                    request.setAttribute(AUTH_USER_ATTR, user.get());
                    return next.next(request);
                }
            }
            throw HttpException.unauthorized("Invalid or expired authentication token.");
        }

        if (request.session() != null && request.session().has("auth_user_id")) {
            String userId = String.valueOf(request.session().get("auth_user_id"));
            Optional<? extends Authenticatable> user = userLoader.apply(userId);
            if (user.isPresent()) {
                request.setAttribute(AUTH_USER_ATTR, user.get());
                return next.next(request);
            }
        }

        throw HttpException.unauthorized("Unauthenticated.");
    }

    public static Optional<Authenticatable> user(Request request) {
        return request.attribute(AUTH_USER_ATTR, Authenticatable.class);
    }

    public static Authenticatable requireUser(Request request) {
        return user(request).orElseThrow(() -> HttpException.unauthorized("Unauthenticated."));
    }
}
