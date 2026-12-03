package dev.larava.validation;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ValidatorTest {

    @Test
    void validatesHappyPathAndReturnsValidatedSubset() {
        Map<String, Object> input = Map.of(
                "name", "Alice",
                "email", "alice@larava.dev",
                "password", "secret123",
                "password_confirmation", "secret123",
                "age", 28,
                "role", "editor",
                "extra_ignored", "value"
        );

        Map<String, Object> validated = Validator.make(input, Map.of(
                "name", "required|string|min:2|max:50",
                "email", "required|email",
                "password", "required|min:6|confirmed",
                "age", "required|integer|between:18,120",
                "role", "required|in:admin,editor,viewer"
        )).validate();

        assertEquals(5, validated.size());
        assertFalse(validated.containsKey("extra_ignored"));
        assertEquals("alice@larava.dev", validated.get("email"));
    }

    @Test
    void collectsDetailedErrorsAndSupportsCustomRules() {
        Map<String, Object> input = Map.of(
                "email", "not-an-email",
                "password", "123",
                "password_confirmation", "456",
                "slug", "bad slug!"
        );

        Validator validator = Validator.make(input, Map.of(
                "name", "required",
                "email", "required|email",
                "password", "required|min:6|confirmed"
        )).rule("slug", (field, val, data) ->
                val != null && val.toString().contains(" ")
                        ? Optional.of("The slug may not contain spaces.")
                        : Optional.empty()
        );

        assertTrue(validator.fails());
        ValidationException ex = assertThrows(ValidationException.class, validator::validate);
        assertTrue(ex.errors().containsKey("name"));
        assertTrue(ex.errors().containsKey("email"));
        assertEquals(2, ex.errors().get("password").size());
        assertEquals("The slug may not contain spaces.", ex.errors().get("slug").getFirst());
    }
}
