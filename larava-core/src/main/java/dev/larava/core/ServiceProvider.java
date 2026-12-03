package dev.larava.core;

/**
 * ServiceProvider registers bindings into the {@link Container} and boots services once all
 * providers have registered.
 */
public interface ServiceProvider {

    /**
     * Register bindings into the container. Do not rely on other providers being booted yet.
     */
    void register(Application app);

    /**
     * Bootstrap application services after all providers have been registered.
     */
    default void boot(Application app) {
    }
}
