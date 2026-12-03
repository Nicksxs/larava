package dev.larava.starter.models;

import dev.larava.auth.Authenticatable;

import java.util.Set;

public record User(long id, String name, String email, String passwordHash, String role, String createdAt)
        implements Authenticatable {

    @Override
    public String authId() {
        return String.valueOf(id);
    }

    @Override
    public String authIdentifier() {
        return email;
    }

    @Override
    public Set<String> roles() {
        return Set.of(role == null ? "user" : role);
    }
}
