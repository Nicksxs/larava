package dev.larava.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Lightweight, explicit IoC Service Container inspired by Laravel's Container.
 * Avoids classpath scanning and reflection magic so dependency wiring stays transparent and fast.
 */
public final class Container {

    private record Binding<T>(Function<Container, T> factory, boolean singleton) {}

    private final Map<Object, Binding<?>> bindings = new ConcurrentHashMap<>();
    private final Map<Object, Object> instances = new ConcurrentHashMap<>();

    public <T> Container bind(Class<T> type, Function<Container, T> factory) {
        bindings.put(type, new Binding<>(factory, false));
        instances.remove(type);
        return this;
    }

    public <T> Container bind(Class<T> type, Supplier<T> supplier) {
        return bind(type, c -> supplier.get());
    }

    public <T> Container singleton(Class<T> type, Function<Container, T> factory) {
        bindings.put(type, new Binding<>(factory, true));
        instances.remove(type);
        return this;
    }

    public <T> Container singleton(Class<T> type, Supplier<T> supplier) {
        return singleton(type, c -> supplier.get());
    }

    public <T> Container instance(Class<T> type, T instance) {
        instances.put(type, instance);
        return this;
    }

    public Container bindNamed(String name, Function<Container, ?> factory, boolean singleton) {
        bindings.put(name, new Binding<>(factory, singleton));
        instances.remove(name);
        return this;
    }

    public boolean has(Class<?> type) {
        return instances.containsKey(type) || bindings.containsKey(type);
    }

    public boolean hasNamed(String name) {
        return instances.containsKey(name) || bindings.containsKey(name);
    }

    @SuppressWarnings("unchecked")
    public <T> T make(Class<T> type) {
        Object existing = instances.get(type);
        if (existing != null) {
            return (T) existing;
        }
        Binding<?> binding = bindings.get(type);
        if (binding == null) {
            throw new IllegalStateException("No binding registered in container for type: " + type.getName());
        }
        if (binding.singleton()) {
            return (T) instances.computeIfAbsent(type, k -> binding.factory().apply(this));
        }
        return (T) binding.factory().apply(this);
    }

    @SuppressWarnings("unchecked")
    public <T> T make(String name, Class<T> type) {
        Object existing = instances.get(name);
        if (existing != null) {
            return type.cast(existing);
        }
        Binding<?> binding = bindings.get(name);
        if (binding == null) {
            throw new IllegalStateException("No binding registered in container for name: " + name);
        }
        if (binding.singleton()) {
            return type.cast(instances.computeIfAbsent(name, k -> binding.factory().apply(this)));
        }
        return type.cast(binding.factory().apply(this));
    }

    public void forget(Class<?> type) {
        bindings.remove(type);
        instances.remove(type);
    }
}
