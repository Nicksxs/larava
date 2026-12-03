package dev.larava.core;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Typed event bus supporting synchronous dispatch and Java 21 Virtual Thread asynchronous dispatch.
 */
public final class EventDispatcher implements AutoCloseable {

    private final Map<Class<?>, List<Consumer<Object>>> listeners = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @SuppressWarnings("unchecked")
    public <E> EventDispatcher listen(Class<E> eventType, Consumer<E> listener) {
        listeners.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>())
                .add(event -> listener.accept((E) event));
        return this;
    }

    public void dispatch(Object event) {
        if (event == null) {
            return;
        }
        List<Consumer<Object>> handlers = listeners.get(event.getClass());
        if (handlers != null) {
            for (Consumer<Object> handler : handlers) {
                handler.accept(event);
            }
        }
    }

    public CompletableFuture<Void> dispatchAsync(Object event) {
        if (event == null) {
            return CompletableFuture.completedFuture(null);
        }
        List<Consumer<Object>> handlers = listeners.get(event.getClass());
        if (handlers == null || handlers.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<?>[] futures = handlers.stream()
                .map(h -> CompletableFuture.runAsync(() -> h.accept(event), executor))
                .toArray(CompletableFuture[]::new);
        return CompletableFuture.allOf(futures);
    }

    public void clear(Class<?> eventType) {
        listeners.remove(eventType);
    }

    @Override
    public void close() {
        executor.close();
    }
}
