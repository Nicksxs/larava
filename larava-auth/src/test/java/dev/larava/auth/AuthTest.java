package dev.larava.auth;

import dev.larava.http.HttpException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AuthTest {

    @Test
    void hashesPasswordsAndEncryptsWithAesGcm() {
        String hashed = Hash.make("super-secret-password");
        assertTrue(Hash.check("super-secret-password", hashed));
        assertFalse(Hash.check("wrong-password", hashed));

        String key = Crypt.generateKey();
        Crypt crypt = new Crypt(key);
        String encrypted = crypt.encryptString("sensitive-payload");
        assertNotEquals("sensitive-payload", encrypted);
        assertEquals("sensitive-payload", crypt.decryptString(encrypted));
    }

    @Test
    void issuesAndVerifiesJwtAndEnforcesGatePolicies() {
        JwtTokenManager jwt = new JwtTokenManager("my-super-secret-jwt-key-2026-larava");
        String token = jwt.issue("42", Duration.ofHours(1), Map.of("role", "admin"));

        JwtTokenManager.JwtClaims claims = jwt.verify(token).orElseThrow();
        assertEquals("42", claims.subject());
        assertEquals("admin", claims.claims().get("role"));
        assertTrue(jwt.verify(token + "tampered").isEmpty());

        Gate gate = new Gate();
        gate.define("delete-post", (user, ownerId) ->
                user.roles().contains("admin") || user.authId().equals(String.valueOf(ownerId)));

        AuthUser alice = new AuthUser("1", "alice@larava.dev", "Alice", Set.of("user"));
        AuthUser admin = new AuthUser("99", "admin@larava.dev", "Admin", Set.of("admin"));

        assertTrue(gate.allows(alice, "delete-post", "1"));
        assertFalse(gate.allows(alice, "delete-post", "2"));
        assertTrue(gate.allows(admin, "delete-post", "2"));
        assertThrows(HttpException.class, () -> gate.authorize(alice, "delete-post", "2"));
    }
}
