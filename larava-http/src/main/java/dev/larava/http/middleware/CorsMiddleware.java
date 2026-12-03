package dev.larava.http.middleware;

import dev.larava.http.HttpMethod;
import dev.larava.http.Middleware;
import dev.larava.http.Request;
import dev.larava.http.Response;

/**
 * Adds CORS headers and handles OPTIONS preflight requests.
 */
public final class CorsMiddleware implements Middleware {

    private final String allowOrigin;
    private final String allowMethods;
    private final String allowHeaders;

    public CorsMiddleware() {
        this("*", "GET, POST, PUT, PATCH, DELETE, OPTIONS", "Content-Type, Authorization, X-Inertia, X-Requested-With");
    }

    public CorsMiddleware(String allowOrigin, String allowMethods, String allowHeaders) {
        this.allowOrigin = allowOrigin;
        this.allowMethods = allowMethods;
        this.allowHeaders = allowHeaders;
    }

    @Override
    public Response handle(Request request, Next next) throws Exception {
        Response res = request.method() == HttpMethod.OPTIONS
                ? Response.noContent()
                : next.next(request);
        return res
                .header("Access-Control-Allow-Origin", allowOrigin)
                .header("Access-Control-Allow-Methods", allowMethods)
                .header("Access-Control-Allow-Headers", allowHeaders);
    }
}
