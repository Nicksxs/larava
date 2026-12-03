package dev.larava.http;

@FunctionalInterface
public interface Handler {
    Response handle(Request request) throws Exception;
}
