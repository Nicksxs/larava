package dev.larava.queue;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Synchronous queue executing jobs immediately on the caller thread; ideal for deterministic tests.
 */
public final class SyncQueue implements Queue {

    private final List<FailedJob> failed = new CopyOnWriteArrayList<>();

    @Override
    public CompletableFuture<Void> dispatch(Job job) {
        try {
            job.handle();
        } catch (Throwable t) {
            failed.add(new FailedJob(job.name(), 1, t, Instant.now()));
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> dispatchAfter(Duration delay, Job job) {
        return dispatch(job);
    }

    @Override
    public List<FailedJob> failedJobs() {
        return Collections.unmodifiableList(failed);
    }
}
