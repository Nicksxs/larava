package dev.larava.http.middleware;

import dev.larava.http.Middleware;
import dev.larava.http.Request;
import dev.larava.http.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logs HTTP method, path, response status, and execution duration in milliseconds.
 */
public final class RequestLoggingMiddleware implements Middleware {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingMiddleware.class);

    @Override
    public Response handle(Request request, Next next) throws Exception {
        long start = System.nanoTime();
        Response response = next.next(request);
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        log.info("{} {} -> {} ({} ms)", request.method(), request.path(), response.status(), String.format("%.2f", elapsedMs));
        return response;
    }
}
