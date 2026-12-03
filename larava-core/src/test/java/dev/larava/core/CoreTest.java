package dev.larava.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CoreTest {

    record UserRegistered(String email) {}

    @Test
    void envLoadsDotEnvFileAndParsesTypes(@TempDir Path tempDir) throws Exception {
        Path dotEnv = tempDir.resolve(".env");
        Files.writeString(dotEnv, """
                # Application settings
                APP_NAME="My Larava App"
                APP_PORT=9090
                APP_DEBUG=true
                export FEATURE_FLAG=yes
                INLINE_COMMENT=hello # trailing comment
                """);

        Env env = Env.load(dotEnv);
        assertEquals("My Larava App", env.get("APP_NAME"));
        assertEquals(9090, env.getInt("APP_PORT", 8080));
        assertTrue(env.getBool("APP_DEBUG", false));
        assertTrue(env.getBool("FEATURE_FLAG", false));
        assertEquals("hello", env.get("INLINE_COMMENT"));
        assertEquals("fallback", env.get("MISSING_KEY", "fallback"));
        assertThrows(IllegalStateException.class, () -> env.require("MISSING_KEY"));
    }

    @Test
    void containerSupportsSingletonTransientAndInstances() {
        Container container = new Container();
        AtomicInteger counter = new AtomicInteger();

        container.singleton(String.class, c -> "singleton-" + counter.incrementAndGet());
        assertEquals("singleton-1", container.make(String.class));
        assertEquals("singleton-1", container.make(String.class));

        container.bind(Integer.class, counter::incrementAndGet);
        assertEquals(2, container.make(Integer.class));
        assertEquals(3, container.make(Integer.class));

        container.bindNamed("greeting", c -> "hello", true);
        assertEquals("hello", container.make("greeting", String.class));
    }

    @Test
    void applicationLifecycleAndEventsWork() throws Exception {
        AtomicInteger providerState = new AtomicInteger();
        AtomicReference<String> asyncReceived = new AtomicReference<>();

        try (Application app = Application.create(Path.of(""), Env.parse(List.of("APP_NAME=TestApp", "APP_ENV=production")))) {
            assertEquals("TestApp", app.config().getString("app.name", ""));
            assertTrue(app.isProduction());

            app.register(new ServiceProvider() {
                @Override
                public void register(Application a) {
                    providerState.addAndGet(1);
                }

                @Override
                public void boot(Application a) {
                    providerState.addAndGet(10);
                }
            });

            assertEquals(1, providerState.get());
            app.boot();
            assertEquals(11, providerState.get());

            app.events().listen(UserRegistered.class, e -> asyncReceived.set(e.email()));
            app.events().dispatchAsync(new UserRegistered("taylor@larava.dev")).join();
            assertEquals("taylor@larava.dev", asyncReceived.get());
        }
    }
}
