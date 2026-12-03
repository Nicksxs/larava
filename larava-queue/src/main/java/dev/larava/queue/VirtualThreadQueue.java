package dev.larava.queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * High-concurrency asynchronous job queue powered by Java 21 Virtual Threads,
 * with automatic retries, backoff, delayed dispatch, and dead-letter failed job tracking.
 */
public final class VirtualThreadQueue implements Queue {

    private static final Logger log = LoggerFactory.getLogger(VirtualThreadQueue.class);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final List<FailedJob> failed = new CopyOnWriteArrayList<>();

    @Override
    public CompletableFuture<Void> dispatch(Job job) {
        return dispatchAfter(Duration.ZERO, job);
    }

    @Override
    public CompletableFuture<Void> dispatchAfter(Duration delay, Job job) {
        return CompletableFuture.runAsync(() -> {
            if (delay != null && !delay.isZero() && !delay.isNegative()) {
                sleepQuietly(delay);
            }
            executeWithRetries(job);
        }, executor);
    }

    private void executeWithRetries(Job job) {
        int maxTries = Math.max(1, job.maxTries());
        Throwable lastError = null;
        for (int attempt = 1; attempt <= maxTries; attempt++) {
            try {
                job.handle();
                return;
            } catch (Throwable t) {
                lastError = t;
                log.warn("Job {} failed on attempt {}/{}: {}", job.name(), attempt, maxTries, t.getMessage());
                if (attempt < maxTries && job.backoff() != null && !job.backoff().isZero()) {
                    sleepQuietly(job.backoff());
                }
            }
        }
        failed.add(new FailedJob(job.name(), maxTries, lastError, Instant.now()));
    }

    private static void sleepQuietly(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public List<FailedJob> failedJobs() {
        return Collections.unmodifiableList(failed);
    }

    @Override
    public void close() {
        executor.close();
    }
}
