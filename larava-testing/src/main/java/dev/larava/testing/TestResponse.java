package dev.larava.testing;

import com.fasterxml.jackson.databind.JsonNode;
import dev.larava.core.Json;
import dev.larava.http.Response;

import java.util.Objects;

/**
 * Fluent HTTP response assertion wrapper inspired by Laravel's {@code TestResponse}.
 */
public final class TestResponse {

    private final Response response;
    private JsonNode jsonTree;

    public TestResponse(Response response) {
        this.response = response;
    }

    public Response raw() {
        return response;
    }

    public int status() {
        return response.status();
    }

    public String body() {
        return response.bodyAsString();
    }

    public JsonNode json() {
        if (jsonTree == null) {
            jsonTree = Json.parseTree(body());
        }
        return jsonTree;
    }

    public JsonNode jsonPath(String dotPath) {
        JsonNode node = json();
        for (String segment : dotPath.split("\\.")) {
            if (node == null || node.isMissingNode()) {
                return null;
            }
            if (node.isArray()) {
                node = node.get(Integer.parseInt(segment));
            } else {
                node = node.get(segment);
            }
        }
        return node;
    }

    public TestResponse assertStatus(int expected) {
        if (response.status() != expected) {
            throw new AssertionError("Expected HTTP status " + expected + " but got " + response.status()
                    + ". Body: " + body());
        }
        return this;
    }

    public TestResponse assertOk() { return assertStatus(200); }
    public TestResponse assertCreated() { return assertStatus(201); }
    public TestResponse assertNoContent() { return assertStatus(204); }
    public TestResponse assertUnauthorized() { return assertStatus(401); }
    public TestResponse assertForbidden() { return assertStatus(403); }
    public TestResponse assertNotFound() { return assertStatus(404); }
    public TestResponse assertUnprocessable() { return assertStatus(422); }

    public TestResponse assertRedirect(String expectedLocation) {
        int s = response.status();
        if (s < 300 || s >= 400) {
            throw new AssertionError("Expected redirect (3xx) but got " + s);
        }
        String loc = response.header("Location");
        if (!Objects.equals(expectedLocation, loc)) {
            throw new AssertionError("Expected redirect Location '" + expectedLocation + "' but got '" + loc + "'");
        }
        return this;
    }

    public TestResponse assertHeader(String name, String expectedValue) {
        String actual = response.header(name);
        if (!Objects.equals(expectedValue, actual)) {
            throw new AssertionError("Expected header " + name + "='" + expectedValue + "' but got '" + actual + "'");
        }
        return this;
    }

    public TestResponse assertSee(String text) {
        if (!body().contains(text)) {
            throw new AssertionError("Expected response body to contain '" + text + "', got: " + body());
        }
        return this;
    }

    public TestResponse assertDontSee(String text) {
        if (body().contains(text)) {
            throw new AssertionError("Expected response body NOT to contain '" + text + "'");
        }
        return this;
    }

    public TestResponse assertJsonHas(String dotPath) {
        JsonNode node = jsonPath(dotPath);
        if (node == null || node.isMissingNode() || node.isNull()) {
            throw new AssertionError("Expected JSON path '" + dotPath + "' to exist in: " + body());
        }
        return this;
    }

    public TestResponse assertJsonPath(String dotPath, Object expected) {
        JsonNode node = jsonPath(dotPath);
        if (node == null || node.isMissingNode()) {
            throw new AssertionError("JSON path '" + dotPath + "' not found in: " + body());
        }
        String actualStr = node.isTextual() ? node.asText() : node.toString();
        String expectedStr = String.valueOf(expected);
        if (!Objects.equals(expectedStr, actualStr)) {
            throw new AssertionError("At JSON path '" + dotPath + "', expected '" + expectedStr + "' but got '" + actualStr + "'");
        }
        return this;
    }
}
