package dev.larava.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Central Larava Application container coordinating environment, configuration,
 * service providers, event dispatching, and graceful shutdown.
 */
public final class Application implements AutoCloseable {

    private final Path basePath;
    private final Env env;
    private final Config config;
    private final Container container;
    private final EventDispatcher events;
    private final List<ServiceProvider> providers = new ArrayList<>();
    private final List<AutoCloseable> shutdownHooks = new ArrayList<>();
    private boolean booted = false;

    private Application(Path basePath, Env env) {
        this.basePath = basePath;
        this.env = env;
        this.config = new Config();
        this.container = new Container();
        this.events = new EventDispatcher();

        this.config.set("app.name", env.get("APP_NAME", "Larava"));
        this.config.set("app.env", env.get("APP_ENV", "local"));
        this.config.set("app.debug", env.getBool("APP_DEBUG", true));
        this.config.set("app.port", env.getInt("APP_PORT", 8080));
        this.config.set("app.key", env.get("APP_KEY", ""));

        this.container.instance(Application.class, this);
        this.container.instance(Env.class, this.env);
        this.container.instance(Config.class, this.config);
        this.container.instance(Container.class, this.container);
        this.container.instance(EventDispatcher.class, this.events);
    }

    public static Application create() {
        Path cwd = Path.of("").toAbsolutePath();
        return create(cwd);
    }

    public static Application create(Path basePath) {
        Env env = Env.load(basePath.resolve(".env"));
        return new Application(basePath, env);
    }

    public static Application create(Path basePath, Env env) {
        return new Application(basePath, env);
    }

    public Application register(ServiceProvider provider) {
        providers.add(provider);
        provider.register(this);
        if (booted) {
            provider.boot(this);
        }
        return this;
    }

    public Application boot() {
        if (!booted) {
            booted = true;
            for (ServiceProvider provider : providers) {
                provider.boot(this);
            }
        }
        return this;
    }

    public Application onShutdown(AutoCloseable hook) {
        shutdownHooks.add(hook);
        return this;
    }

    public Path basePath() {
        return basePath;
    }

    public Env env() {
        return env;
    }

    public Config config() {
        return config;
    }

    public Container container() {
        return container;
    }

    public EventDispatcher events() {
        return events;
    }

    public <T> T make(Class<T> type) {
        return container.make(type);
    }

    public boolean isBooted() {
        return booted;
    }

    public boolean isProduction() {
        return "production".equalsIgnoreCase(config.getString("app.env", "local"));
    }

    @Override
    public void close() {
        for (int i = shutdownHooks.size() - 1; i >= 0; i--) {
            try {
                shutdownHooks.get(i).close();
            } catch (Exception ignored) {
            }
        }
        events.close();
    }
}
