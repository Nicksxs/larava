package dev.larava.queue;

import java.time.Instant;

public record FailedJob(String jobName, int attempts, Throwable error, Instant failedAt) {}
