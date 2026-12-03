package dev.larava.http;

import dev.larava.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Default exception handler converting Larava exceptions into clean JSON or HTML HTTP responses.
 */
public class ExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ExceptionHandler.class);
    private final boolean debug;

    public ExceptionHandler(boolean debug) {
        this.debug = debug;
    }

    public Response render(Request request, Throwable error) {
        if (error instanceof ValidationException ve) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", ve.getMessage());
            body.put("errors", ve.errors());
            return Response.json(422, body);
        }
        if (error instanceof HttpException he) {
            if (request.wantsJson()) {
                return Response.json(he.status(), Map.of("message", he.getMessage()));
            }
            return Response.html(he.status(), "<h1>" + he.status() + " - " + he.getMessage() + "</h1>");
        }
        log.error("Unhandled exception on {} {}", request.method(), request.path(), error);
        if (request.wantsJson()) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("message", debug ? String.valueOf(error.getMessage()) : "Internal Server Error");
            if (debug) {
                body.put("exception", error.getClass().getName());
            }
            return Response.json(500, body);
        }
        return Response.html(500, "<h1>500 - Internal Server Error</h1>");
    }
}
