package dev.larava.view;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight Blade-inspired template engine supporting:
 * <ul>
 *   <li>{@code {{ var }}} (HTML-escaped) and {@code {!! var !!}} (raw)</li>
 *   <li>{@code @extends('layout')}, {@code @section('name')...@endsection}, {@code @yield('name')}</li>
 *   <li>{@code @include('partial')}</li>
 *   <li>{@code @if(cond) ... @else ... @endif}</li>
 *   <li>{@code @foreach(items as item) ... @endforeach}</li>
 * </ul>
 */
public final class BladeEngine {

    private static final Pattern EXTENDS_PATTERN = Pattern.compile("@extends\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)");
    private static final Pattern SECTION_PATTERN = Pattern.compile("@section\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)(.*?)@endsection", Pattern.DOTALL);
    private static final Pattern YIELD_PATTERN = Pattern.compile("@yield\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)");
    private static final Pattern INCLUDE_PATTERN = Pattern.compile("@include\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)");
    private static final Pattern FOREACH_PATTERN = Pattern.compile("@foreach\\(\\s*([\\w.]+)\\s+as\\s+(\\w+)\\s*\\)(.*?)@endforeach", Pattern.DOTALL);
    private static final Pattern IF_PATTERN = Pattern.compile("@if\\(\\s*([^)]+)\\s*\\)(.*?)@endif", Pattern.DOTALL);
    private static final Pattern RAW_EXPR_PATTERN = Pattern.compile("\\{!!\\s*([^!]+?)\\s*!!}");
    private static final Pattern ESCAPED_EXPR_PATTERN = Pattern.compile("\\{\\{\\s*([^}]+?)\\s*}}");

    private final Path viewsDirectory;
    private final String classpathPrefix;

    public BladeEngine() {
        this(null, "templates");
    }

    public BladeEngine(Path viewsDirectory) {
        this(viewsDirectory, "templates");
    }

    public BladeEngine(Path viewsDirectory, String classpathPrefix) {
        this.viewsDirectory = viewsDirectory;
        this.classpathPrefix = classpathPrefix;
    }

    public String render(String viewName, Map<String, Object> data) {
        String template = loadTemplate(viewName);
        return renderString(template, data);
    }

    public String renderString(String template, Map<String, Object> data) {
        Map<String, Object> ctx = new HashMap<>(data == null ? Map.of() : data);
        String resolved = resolveLayout(template);
        resolved = resolveIncludes(resolved);
        resolved = evaluateBlocks(resolved, ctx);
        return resolved;
    }

    private String resolveLayout(String template) {
        Matcher extendsMatcher = EXTENDS_PATTERN.matcher(template);
        if (!extendsMatcher.find()) {
            return template;
        }
        String layoutName = extendsMatcher.group(1);
        Map<String, String> sections = new HashMap<>();
        Matcher sectionMatcher = SECTION_PATTERN.matcher(template);
        while (sectionMatcher.find()) {
            sections.put(sectionMatcher.group(1), sectionMatcher.group(2).trim());
        }
        String layout = loadTemplate(layoutName);
        Matcher yieldMatcher = YIELD_PATTERN.matcher(layout);
        StringBuilder sb = new StringBuilder();
        while (yieldMatcher.find()) {
            String sectionName = yieldMatcher.group(1);
            String replacement = sections.getOrDefault(sectionName, "");
            yieldMatcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        yieldMatcher.appendTail(sb);
        return sb.toString();
    }

    private String resolveIncludes(String template) {
        Matcher matcher = INCLUDE_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String partial = loadTemplate(matcher.group(1));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(partial));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String evaluateBlocks(String template, Map<String, Object> ctx) {
        String result = evaluateForeach(template, ctx);
        result = evaluateIfs(result, ctx);
        result = evaluateExpressions(result, ctx);
        return result;
    }

    private String evaluateForeach(String template, Map<String, Object> ctx) {
        Matcher matcher = FOREACH_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String collectionExpr = matcher.group(1).trim();
            String itemVar = matcher.group(2).trim();
            String body = matcher.group(3);
            Object resolved = resolveValue(collectionExpr, ctx);
            StringBuilder loopOut = new StringBuilder();
            if (resolved instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    Map<String, Object> childCtx = new HashMap<>(ctx);
                    childCtx.put(itemVar, item);
                    loopOut.append(evaluateBlocks(body, childCtx));
                }
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(loopOut.toString()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String evaluateIfs(String template, Map<String, Object> ctx) {
        Matcher matcher = IF_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String condition = matcher.group(1).trim();
            String body = matcher.group(2);
            String trueBranch = body;
            String falseBranch = "";
            int elseIdx = body.indexOf("@else");
            if (elseIdx >= 0) {
                trueBranch = body.substring(0, elseIdx);
                falseBranch = body.substring(elseIdx + 5);
            }
            String chosen = isTruthy(condition, ctx) ? trueBranch : falseBranch;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(evaluateBlocks(chosen, ctx)));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String evaluateExpressions(String template, Map<String, Object> ctx) {
        Matcher raw = RAW_EXPR_PATTERN.matcher(template);
        StringBuilder sbRaw = new StringBuilder();
        while (raw.find()) {
            Object val = resolveValue(raw.group(1).trim(), ctx);
            raw.appendReplacement(sbRaw, Matcher.quoteReplacement(val == null ? "" : String.valueOf(val)));
        }
        raw.appendTail(sbRaw);

        Matcher esc = ESCAPED_EXPR_PATTERN.matcher(sbRaw.toString());
        StringBuilder sbEsc = new StringBuilder();
        while (esc.find()) {
            Object val = resolveValue(esc.group(1).trim(), ctx);
            String str = val == null ? "" : escapeHtml(String.valueOf(val));
            esc.appendReplacement(sbEsc, Matcher.quoteReplacement(str));
        }
        esc.appendTail(sbEsc);
        return sbEsc.toString();
    }

    private boolean isTruthy(String condition, Map<String, Object> ctx) {
        boolean negate = condition.startsWith("!");
        String expr = negate ? condition.substring(1).trim() : condition;
        Object val = resolveValue(expr, ctx);
        boolean truthy;
        if (val == null) {
            truthy = false;
        } else if (val instanceof Boolean b) {
            truthy = b;
        } else if (val instanceof String s) {
            truthy = !s.isBlank();
        } else if (val instanceof Number n) {
            truthy = n.doubleValue() != 0.0;
        } else if (val instanceof Collection<?> c) {
            truthy = !c.isEmpty();
        } else if (val instanceof Map<?, ?> m) {
            truthy = !m.isEmpty();
        } else {
            truthy = true;
        }
        return negate != truthy;
    }

    private Object resolveValue(String expression, Map<String, Object> ctx) {
        String[] parts = expression.split("\\.");
        Object current = ctx.get(parts[0]);
        for (int i = 1; i < parts.length && current != null; i++) {
            current = readProperty(current, parts[i]);
        }
        return current;
    }

    private Object readProperty(Object target, String prop) {
        if (target instanceof Map<?, ?> map) {
            return map.get(prop);
        }
        Class<?> cls = target.getClass();
        try {
            Method recordAccessor = cls.getMethod(prop);
            return recordAccessor.invoke(target);
        } catch (Exception ignored) {
        }
        String getter = "get" + Character.toUpperCase(prop.charAt(0)) + prop.substring(1);
        try {
            Method m = cls.getMethod(getter);
            return m.invoke(target);
        } catch (Exception ignored) {
        }
        String boolGetter = "is" + Character.toUpperCase(prop.charAt(0)) + prop.substring(1);
        try {
            Method m = cls.getMethod(boolGetter);
            return m.invoke(target);
        } catch (Exception ignored) {
        }
        return null;
    }

    private String loadTemplate(String viewName) {
        String relative = viewName.replace('.', '/') + ".blade.html";
        if (viewsDirectory != null) {
            Path file = viewsDirectory.resolve(relative);
            if (Files.exists(file)) {
                try {
                    return Files.readString(file, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new IllegalStateException("Failed to read view: " + file, e);
                }
            }
        }
        String resourcePath = classpathPrefix + "/" + relative;
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath)) {
            if (in != null) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read classpath view: " + resourcePath, e);
        }
        throw new IllegalArgumentException("View not found: " + viewName + " (looked for " + relative + ")");
    }

    public static String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
