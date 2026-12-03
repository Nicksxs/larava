package dev.larava.validation;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Laravel-inspired data validator supporting pipe-delimited rule strings (e.g. {@code "required|email|max:255"})
 * as well as custom {@link ValidationRule} lambdas.
 */
public final class Validator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern ALPHA_NUM_PATTERN = Pattern.compile("^[A-Za-z0-9]+$");

    private final Map<String, Object> data;
    private final Map<String, List<String>> stringRules;
    private final Map<String, List<ValidationRule>> customRules;
    private Map<String, List<String>> errors;

    private Validator(Map<String, Object> data,
                      Map<String, List<String>> stringRules,
                      Map<String, List<ValidationRule>> customRules) {
        this.data = data == null ? Map.of() : data;
        this.stringRules = stringRules;
        this.customRules = customRules;
    }

    public static Validator make(Map<String, Object> data, Map<String, String> rules) {
        Map<String, List<String>> parsed = new LinkedHashMap<>();
        rules.forEach((field, ruleExpr) -> {
            List<String> parts = Arrays.stream(ruleExpr.split("\\|"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            parsed.put(field, parts);
        });
        return new Validator(data, parsed, new LinkedHashMap<>());
    }

    public Validator rule(String field, ValidationRule customRule) {
        this.customRules.computeIfAbsent(field, k -> new ArrayList<>()).add(customRule);
        this.errors = null;
        return this;
    }

    public boolean passes() {
        return errors().isEmpty();
    }

    public boolean fails() {
        return !passes();
    }

    public Map<String, List<String>> errors() {
        if (this.errors != null) {
            return this.errors;
        }
        Map<String, List<String>> result = new LinkedHashMap<>();

        for (Map.Entry<String, List<String>> entry : stringRules.entrySet()) {
            String field = entry.getKey();
            List<String> rules = entry.getValue();
            Object value = data.get(field);
            boolean nullable = rules.contains("nullable");
            boolean required = rules.contains("required");

            if (isEmpty(value)) {
                if (required) {
                    addError(result, field, "The " + field + " field is required.");
                }
                if (!required || nullable) {
                    continue;
                }
                continue;
            }

            for (String rule : rules) {
                if (rule.equals("required") || rule.equals("nullable")) {
                    continue;
                }
                applyBuiltinRule(field, value, rule, result);
            }
        }

        for (Map.Entry<String, List<ValidationRule>> entry : customRules.entrySet()) {
            String field = entry.getKey();
            Object value = data.get(field);
            for (ValidationRule custom : entry.getValue()) {
                Optional<String> msg = custom.check(field, value, data);
                msg.ifPresent(m -> addError(result, field, m));
            }
        }

        this.errors = Collections.unmodifiableMap(result);
        return this.errors;
    }

    /**
     * Validates the data and returns only the validated fields, or throws {@link ValidationException}.
     */
    public Map<String, Object> validate() {
        if (fails()) {
            throw new ValidationException(errors());
        }
        Map<String, Object> validated = new LinkedHashMap<>();
        for (String field : stringRules.keySet()) {
            if (data.containsKey(field)) {
                validated.put(field, data.get(field));
            }
        }
        for (String field : customRules.keySet()) {
            if (data.containsKey(field)) {
                validated.put(field, data.get(field));
            }
        }
        return validated;
    }

    private void applyBuiltinRule(String field, Object value, String rule, Map<String, List<String>> errors) {
        String name = rule;
        String param = "";
        int colon = rule.indexOf(':');
        if (colon > 0) {
            name = rule.substring(0, colon);
            param = rule.substring(colon + 1);
        }

        switch (name) {
            case "string" -> {
                if (!(value instanceof String)) {
                    addError(errors, field, "The " + field + " field must be a string.");
                }
            }
            case "integer" -> {
                if (!isInteger(value)) {
                    addError(errors, field, "The " + field + " field must be an integer.");
                }
            }
            case "numeric" -> {
                if (asDouble(value) == null) {
                    addError(errors, field, "The " + field + " field must be a number.");
                }
            }
            case "boolean" -> {
                if (!isBoolean(value)) {
                    addError(errors, field, "The " + field + " field must be true or false.");
                }
            }
            case "email" -> {
                if (!(value instanceof String s) || !EMAIL_PATTERN.matcher(s).matches()) {
                    addError(errors, field, "The " + field + " field must be a valid email address.");
                }
            }
            case "url" -> {
                if (!isValidUrl(value)) {
                    addError(errors, field, "The " + field + " field must be a valid URL.");
                }
            }
            case "uuid" -> {
                if (!isValidUuid(value)) {
                    addError(errors, field, "The " + field + " field must be a valid UUID.");
                }
            }
            case "alpha_num" -> {
                if (!(value instanceof String s) || !ALPHA_NUM_PATTERN.matcher(s).matches()) {
                    addError(errors, field, "The " + field + " field must only contain letters and numbers.");
                }
            }
            case "min" -> {
                double min = Double.parseDouble(param);
                if (sizeOf(value) < min) {
                    addError(errors, field, "The " + field + " field must be at least " + param + ".");
                }
            }
            case "max" -> {
                double max = Double.parseDouble(param);
                if (sizeOf(value) > max) {
                    addError(errors, field, "The " + field + " field must not be greater than " + param + ".");
                }
            }
            case "between" -> {
                String[] bounds = param.split(",");
                double min = Double.parseDouble(bounds[0].trim());
                double max = Double.parseDouble(bounds[1].trim());
                double size = sizeOf(value);
                if (size < min || size > max) {
                    addError(errors, field, "The " + field + " field must be between " + bounds[0].trim() + " and " + bounds[1].trim() + ".");
                }
            }
            case "in" -> {
                List<String> allowed = Arrays.stream(param.split(",")).map(String::trim).toList();
                if (!allowed.contains(String.valueOf(value))) {
                    addError(errors, field, "The selected " + field + " is invalid.");
                }
            }
            case "not_in" -> {
                List<String> disallowed = Arrays.stream(param.split(",")).map(String::trim).toList();
                if (disallowed.contains(String.valueOf(value))) {
                    addError(errors, field, "The selected " + field + " is invalid.");
                }
            }
            case "regex" -> {
                if (!Pattern.compile(param).matcher(String.valueOf(value)).matches()) {
                    addError(errors, field, "The " + field + " field format is invalid.");
                }
            }
            case "confirmed" -> {
                Object confirmation = data.get(field + "_confirmation");
                if (!value.equals(confirmation)) {
                    addError(errors, field, "The " + field + " field confirmation does not match.");
                }
            }
            case "array" -> {
                if (!(value instanceof Collection<?>) && !value.getClass().isArray()) {
                    addError(errors, field, "The " + field + " field must be an array.");
                }
            }
            default -> throw new IllegalArgumentException("Unknown validation rule: " + rule);
        }
    }

    private static boolean isEmpty(Object value) {
        if (value == null) return true;
        if (value instanceof String s) return s.isBlank();
        if (value instanceof Collection<?> c) return c.isEmpty();
        if (value instanceof Map<?, ?> m) return m.isEmpty();
        return false;
    }

    private static double sizeOf(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        if (value instanceof String s) return s.length();
        if (value instanceof Collection<?> c) return c.size();
        if (value instanceof Map<?, ?> m) return m.size();
        return String.valueOf(value).length();
    }

    private static boolean isInteger(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return true;
        }
        if (value instanceof String s) {
            try {
                Long.parseLong(s.trim());
                return true;
            } catch (NumberFormatException ignored) {
            }
        }
        return false;
    }

    private static Double asDouble(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        if (value instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private static boolean isBoolean(Object value) {
        if (value instanceof Boolean) return true;
        if (value instanceof String s) {
            String lower = s.trim().toLowerCase();
            return lower.equals("true") || lower.equals("false") || lower.equals("1") || lower.equals("0");
        }
        return false;
    }

    private static boolean isValidUrl(Object value) {
        if (!(value instanceof String s)) return false;
        try {
            URI uri = URI.create(s);
            return uri.getScheme() != null && (uri.getScheme().equals("http") || uri.getScheme().equals("https")) && uri.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean isValidUuid(Object value) {
        if (!(value instanceof String s)) return false;
        try {
            UUID.fromString(s);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void addError(Map<String, List<String>> errors, String field, String message) {
        errors.computeIfAbsent(field, k -> new ArrayList<>()).add(message);
    }
}
