package dev.larava.http;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight, zero-bloat HTTP server built directly on JDK's {@link HttpServer} and
 * Java 21 Virtual Threads ({@link Executors#newVirtualThreadPerTaskExecutor()}).
 */
public final class LaravaServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LaravaServer.class);

    private final Router router;
    private final String host;
    private final int port;
    private HttpServer server;
    private ExecutorService executor;

    public LaravaServer(Router router, String host, int port) {
        this.router = router;
        this.host = host;
        this.port = port;
    }

    public LaravaServer(Router router, int port) {
        this(router, "0.0.0.0", port);
    }

    public LaravaServer start() {
        try {
            this.server = HttpServer.create(new InetSocketAddress(host, port), 0);
            this.executor = Executors.newVirtualThreadPerTaskExecutor();
            this.server.setExecutor(executor);
            this.server.createContext("/", this::handleExchange);
            this.server.start();
            log.info("Larava server listening on http://{}:{} (Virtual Threads enabled)", host, actualPort());
            return this;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start Larava HTTP server on " + host + ":" + port, e);
        }
    }

    public int actualPort() {
        if (server == null) {
            return port;
        }
        return server.getAddress().getPort();
    }

    private void handleExchange(HttpExchange exchange) throws IOException {
        try {
            HttpMethod method = HttpMethod.parse(exchange.getRequestMethod());
            String path = exchange.getRequestURI().getPath();
            Map<String, String> query = Request.parseQueryString(exchange.getRequestURI().getRawQuery());

            Map<String, String> headers = new LinkedHashMap<>();
            Headers reqHeaders = exchange.getRequestHeaders();
            for (Map.Entry<String, List<String>> entry : reqHeaders.entrySet()) {
                if (!entry.getValue().isEmpty()) {
                    headers.put(entry.getKey(), String.join(", ", entry.getValue()));
                }
            }

            byte[] body = exchange.getRequestBody().readAllBytes();
            String remote = exchange.getRemoteAddress() != null
                    ? exchange.getRemoteAddress().getAddress().getHostAddress()
                    : "127.0.0.1";

            Request request = new Request(method, path, query, headers, body, remote);
            Response response = router.dispatch(request);

            Headers resHeaders = exchange.getResponseHeaders();
            response.headers().forEach(resHeaders::set);
            for (String cookie : response.setCookies()) {
                resHeaders.add("Set-Cookie", cookie);
            }

            byte[] outBytes = response.body();
            if (response.status() == 204 || method == HttpMethod.HEAD) {
                exchange.sendResponseHeaders(response.status(), -1);
            } else {
                exchange.sendResponseHeaders(response.status(), outBytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(outBytes);
                }
            }
        } finally {
            exchange.close();
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.close();
            executor = null;
        }
    }

    @Override
    public void close() {
        stop();
    }
}
