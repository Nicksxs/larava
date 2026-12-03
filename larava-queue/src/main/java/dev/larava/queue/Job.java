package dev.larava.queue;

import java.time.Duration;

/**
 * Background job contract executed by a {@link Queue}.
 */
@FunctionalInterface
public interface Job {

    void handle() throws Exception;

    default String name() {
        return getClass().getSimpleName().isEmpty() ? "LambdaJob" : getClass().getSimpleName();
    }

    default int maxTries() {
        return 3;
    }

    default Duration backoff() {
        return Duration.ofMillis(50);
    }
}
