package dev.larava.http;

public enum HttpMethod {
    GET, POST, PUT, PATCH, DELETE, OPTIONS, HEAD;

    public static HttpMethod parse(String method) {
        return HttpMethod.valueOf(method.trim().toUpperCase());
    }
}
