package dev.larava.http;

/**
 * HTTP middleware forming a composable onion-style pipeline around route handlers.
 */
@FunctionalInterface
public interface Middleware {

    @FunctionalInterface
    interface Next {
        Response next(Request request) throws Exception;
    }

    Response handle(Request request, Next next) throws Exception;
}
