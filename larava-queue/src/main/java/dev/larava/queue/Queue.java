package dev.larava.queue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface Queue extends AutoCloseable {

    CompletableFuture<Void> dispatch(Job job);

    CompletableFuture<Void> dispatchAfter(Duration delay, Job job);

    List<FailedJob> failedJobs();

    @Override
    default void close() {
    }
}
