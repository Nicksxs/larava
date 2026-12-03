package dev.larava.validation;

import java.util.Map;
import java.util.Optional;

/**
 * Custom validation rule returning an optional error message when validation fails.
 */
@FunctionalInterface
public interface ValidationRule {
    Optional<String> check(String field, Object value, Map<String, Object> data);
}
