package dev.larava.http;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Represents a single registered route with compiled path parameter matching and middleware stack.
 */
public final class Route {

    private static final Pattern PARAM_PATTERN = Pattern.compile("\\{([a-zA-Z_][a-zA-Z0-9_]*)}");

    private final HttpMethod method;
    private final String uri;
    private final Handler handler;
    private final List<Middleware> middlewares;
    private final Pattern compiledPattern;
    private final List<String> paramNames;
    private String name;

    public Route(HttpMethod method, String uri, Handler handler, List<Middleware> middlewares) {
        this.method = method;
        this.uri = Request.normalizePath(uri);
        this.handler = handler;
        this.middlewares = new ArrayList<>(middlewares);
        this.paramNames = new ArrayList<>();
        this.compiledPattern = compile(this.uri, this.paramNames);
    }

    private static Pattern compile(String uri, List<String> paramNames) {
        Matcher matcher = PARAM_PATTERN.matcher(uri);
        StringBuilder regex = new StringBuilder("^");
        int lastEnd = 0;
        while (matcher.find()) {
            regex.append(Pattern.quote(uri.substring(lastEnd, matcher.start())));
            paramNames.add(matcher.group(1));
            regex.append("([^/]+)");
            lastEnd = matcher.end();
        }
        regex.append(Pattern.quote(uri.substring(lastEnd)));
        regex.append("$");
        return Pattern.compile(regex.toString());
    }

    public Map<String, String> match(HttpMethod requestMethod, String requestPath) {
        if (this.method != requestMethod) {
            return null;
        }
        Matcher matcher = compiledPattern.matcher(requestPath);
        if (!matcher.matches()) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < paramNames.size(); i++) {
            params.put(paramNames.get(i), matcher.group(i + 1));
        }
        return params;
    }

    public Route name(String name) {
        this.name = name;
        return this;
    }

    public Route middleware(Middleware... extra) {
        Collections.addAll(this.middlewares, extra);
        return this;
    }

    public HttpMethod method() {
        return method;
    }

    public String uri() {
        return uri;
    }

    public String name() {
        return name;
    }

    public Handler handler() {
        return handler;
    }

    public List<Middleware> middlewares() {
        return Collections.unmodifiableList(middlewares);
    }

    public String buildUrl(Map<String, ?> params) {
        String url = uri;
        if (params != null) {
            for (Map.Entry<String, ?> entry : params.entrySet()) {
                url = url.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
            }
        }
        return url;
    }
}
