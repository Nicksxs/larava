package dev.larava.auth;

import java.util.Set;

/**
 * Contract for authenticated user principals.
 */
public interface Authenticatable {
    String authId();
    String authIdentifier();
    default Set<String> roles() {
        return Set.of();
    }
}
