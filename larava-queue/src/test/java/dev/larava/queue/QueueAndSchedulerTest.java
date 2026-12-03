package dev.larava.queue;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class QueueAndSchedulerTest {

    @Test
    void virtualThreadQueueRetriesAndRecordsFailedJobs() {
        try (VirtualThreadQueue queue = new VirtualThreadQueue()) {
            AtomicInteger attempts = new AtomicInteger();
            queue.dispatch(new Job() {
                @Override
                public void handle() {
                    if (attempts.incrementAndGet() < 2) {
                        throw new RuntimeException("transient failure");
                    }
                }

                @Override
                public Duration backoff() {
                    return Duration.ofMillis(5);
                }
            }).join();
            assertEquals(2, attempts.get());
            assertTrue(queue.failedJobs().isEmpty());

            queue.dispatch(new Job() {
                @Override
                public void handle() {
                    throw new IllegalStateException("permanent failure");
                }

                @Override
                public int maxTries() {
                    return 2;
                }

                @Override
                public Duration backoff() {
                    return Duration.ofMillis(5);
                }
            }).join();
            assertEquals(1, queue.failedJobs().size());
            assertEquals(2, queue.failedJobs().getFirst().attempts());
        }
    }

    @Test
    void schedulerEvaluatesCronExpressionsAccurately() {
        Scheduler scheduler = new Scheduler();
        AtomicInteger hits = new AtomicInteger();
        scheduler.call("cleanup", hits::incrementAndGet).dailyAt(3, 30);
        scheduler.call("heartbeat", hits::incrementAndGet).everyFiveMinutes();

        ZonedDateTime at330 = ZonedDateTime.of(2026, 12, 3, 3, 30, 0, 0, ZoneOffset.UTC);
        assertEquals(2, scheduler.runDue(at330));

        ZonedDateTime at331 = ZonedDateTime.of(2026, 12, 3, 3, 31, 0, 0, ZoneOffset.UTC);
        assertEquals(0, scheduler.runDue(at331));
        assertEquals(2, hits.get());
    }
}
