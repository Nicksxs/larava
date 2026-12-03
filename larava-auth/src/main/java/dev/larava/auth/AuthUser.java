package dev.larava.auth;

import java.util.Set;

/**
 * Default immutable authenticated user record.
 */
public record AuthUser(String id, String email, String name, Set<String> roles) implements Authenticatable {

    public AuthUser(String id, String email, String name) {
        this(id, email, name, Set.of("user"));
    }

    @Override
    public String authId() {
        return id;
    }

    @Override
    public String authIdentifier() {
        return email;
    }
}
