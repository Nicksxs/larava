package dev.larava.validation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thrown when input validation fails; carries field-level error messages suitable for HTTP 422 responses.
 */
public class ValidationException extends RuntimeException {

    private final Map<String, List<String>> errors;

    public ValidationException(Map<String, List<String>> errors) {
        super(buildMessage(errors));
        Map<String, List<String>> copy = new LinkedHashMap<>();
        errors.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        this.errors = Collections.unmodifiableMap(copy);
    }

    private static String buildMessage(Map<String, List<String>> errors) {
        if (errors.isEmpty()) {
            return "The given data was invalid.";
        }
        String first = errors.values().iterator().next().getFirst();
        int count = errors.values().stream().mapToInt(List::size).sum();
        if (count == 1) {
            return first;
        }
        return first + " (and " + (count - 1) + " more error" + (count - 1 == 1 ? "" : "s") + ")";
    }

    public Map<String, List<String>> errors() {
        return errors;
    }
}
