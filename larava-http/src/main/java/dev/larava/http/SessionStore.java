package dev.larava.http;

import java.util.Optional;

public interface SessionStore {
    Optional<Session> find(String sessionId);
    void save(Session session);
    void delete(String sessionId);
}
