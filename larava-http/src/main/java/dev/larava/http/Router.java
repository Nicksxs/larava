package dev.larava.http;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Expressive Laravel-style HTTP Router supporting route groups, prefixes, web/api splits,
 * named routes, global middleware, and composable per-route middleware pipelines.
 */
public final class Router {

    private final List<Route> routes = new ArrayList<>();
    private final List<Middleware> globalMiddlewares = new ArrayList<>();
    private ExceptionHandler exceptionHandler = new ExceptionHandler(true);

    private String currentPrefix = "";
    private final List<Middleware> groupMiddlewares = new ArrayList<>();

    public Router use(Middleware middleware) {
        globalMiddlewares.add(middleware);
        return this;
    }

    public Router exceptionHandler(ExceptionHandler handler) {
        this.exceptionHandler = handler;
        return this;
    }

    public Route get(String uri, Handler handler) {
        return addRoute(HttpMethod.GET, uri, handler);
    }

    public Route post(String uri, Handler handler) {
        return addRoute(HttpMethod.POST, uri, handler);
    }

    public Route put(String uri, Handler handler) {
        return addRoute(HttpMethod.PUT, uri, handler);
    }

    public Route patch(String uri, Handler handler) {
        return addRoute(HttpMethod.PATCH, uri, handler);
    }

    public Route delete(String uri, Handler handler) {
        return addRoute(HttpMethod.DELETE, uri, handler);
    }

    public Route options(String uri, Handler handler) {
        return addRoute(HttpMethod.OPTIONS, uri, handler);
    }

    public Route addRoute(HttpMethod method, String uri, Handler handler) {
        String fullUri = joinPaths(currentPrefix, uri);
        Route route = new Route(method, fullUri, handler, groupMiddlewares);
        routes.add(route);
        return route;
    }

    public Router group(String prefix, Consumer<Router> callback) {
        return group(prefix, List.of(), callback);
    }

    public Router group(String prefix, List<Middleware> middlewares, Consumer<Router> callback) {
        String previousPrefix = this.currentPrefix;
        int prevMiddlewareSize = this.groupMiddlewares.size();

        this.currentPrefix = joinPaths(previousPrefix, prefix);
        this.groupMiddlewares.addAll(middlewares);
        try {
            callback.accept(this);
        } finally {
            this.currentPrefix = previousPrefix;
            while (this.groupMiddlewares.size() > prevMiddlewareSize) {
                this.groupMiddlewares.removeLast();
            }
        }
        return this;
    }

    /**
     * Registers browser-facing web routes (mirrors {@code routes/web} in Laravel PHP, Rust, and Go).
     */
    public Router web(List<Middleware> webMiddlewares, Consumer<Router> callback) {
        return group("", webMiddlewares, callback);
    }

    /**
     * Registers stateless API routes under {@code /api} (mirrors {@code routes/api} in Laravel PHP, Rust, and Go).
     */
    public Router api(List<Middleware> apiMiddlewares, Consumer<Router> callback) {
        return group("/api", apiMiddlewares, callback);
    }

    public Router api(Consumer<Router> callback) {
        return api(List.of(), callback);
    }

    public List<Route> routes() {
        return Collections.unmodifiableList(routes);
    }

    public String url(String routeName, Map<String, ?> params) {
        for (Route route : routes) {
            if (routeName.equals(route.name())) {
                return route.buildUrl(params);
            }
        }
        throw new IllegalArgumentException("Route not defined: " + routeName);
    }

    public Response dispatch(Request request) {
        try {
            Route matched = null;
            Map<String, String> params = null;
            for (Route route : routes) {
                Map<String, String> candidate = route.match(request.method(), request.path());
                if (candidate != null) {
                    matched = route;
                    params = candidate;
                    break;
                }
            }

            List<Middleware> pipeline = new ArrayList<>(globalMiddlewares);
            Handler terminal;
            if (matched != null) {
                request.setPathParams(params);
                pipeline.addAll(matched.middlewares());
                terminal = matched.handler();
            } else {
                terminal = req -> {
                    throw HttpException.notFound("Route not found: " + req.method() + " " + req.path());
                };
            }

            return executePipeline(request, pipeline, 0, terminal);
        } catch (Throwable error) {
            return exceptionHandler.render(request, error);
        }
    }

    private Response executePipeline(Request req, List<Middleware> pipeline, int idx, Handler terminal) throws Exception {
        if (idx >= pipeline.size()) {
            return terminal.handle(req);
        }
        Middleware current = pipeline.get(idx);
        return current.handle(req, nextReq -> executePipeline(nextReq, pipeline, idx + 1, terminal));
    }

    private static String joinPaths(String prefix, String uri) {
        String p = prefix == null ? "" : prefix.trim();
        String u = uri == null ? "" : uri.trim();
        if (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        if (!u.isEmpty() && !u.startsWith("/")) u = "/" + u;
        String combined = p + u;
        return Request.normalizePath(combined);
    }
}
