package dev.larava.view;

import dev.larava.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Inertia.js protocol helper enabling React/Vue/Svelte SPAs without building a separate REST API.
 */
public final class Inertia {

    public static final String HEADER_INERTIA = "X-Inertia";
    public static final String HEADER_VERSION = "X-Inertia-Version";

    private Inertia() {
    }

    public static Map<String, Object> pageObject(String component, Map<String, Object> props, String url, String version) {
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("component", component);
        page.put("props", props == null ? Map.of() : props);
        page.put("url", url);
        page.put("version", version == null ? "1" : version);
        return page;
    }

    public static String htmlShell(String title, Map<String, Object> pageObject) {
        String encodedPage = BladeEngine.escapeHtml(Json.encode(pageObject));
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>%s</title>
                </head>
                <body>
                    <div id="app" data-page="%s"></div>
                </body>
                </html>
                """.formatted(BladeEngine.escapeHtml(title), encodedPage);
    }
}
