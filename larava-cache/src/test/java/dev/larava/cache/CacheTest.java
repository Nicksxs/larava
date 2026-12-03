package dev.larava.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CacheTest {

    static class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        void advance(Duration d) {
            this.current = this.current.plus(d);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void memoryCacheSupportsTtlRememberAndRateLimiter() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-03T12:00:00Z"));
        MemoryCacheStore cache = new MemoryCacheStore(clock);
        AtomicInteger loads = new AtomicInteger();

        String first = cache.remember("greeting", Duration.ofSeconds(30), String.class, () -> "hello-" + loads.incrementAndGet());
        String second = cache.remember("greeting", Duration.ofSeconds(30), String.class, () -> "hello-" + loads.incrementAndGet());
        assertEquals("hello-1", first);
        assertEquals("hello-1", second);
        assertEquals(1, loads.get());

        clock.advance(Duration.ofSeconds(31));
        assertFalse(cache.has("greeting"));

        RateLimiter limiter = new RateLimiter(cache);
        assertEquals(1, limiter.hit("ip:1.2.3.4", Duration.ofMinutes(1)));
        assertEquals(2, limiter.hit("ip:1.2.3.4", Duration.ofMinutes(1)));
        assertTrue(limiter.tooManyAttempts("ip:1.2.3.4", 2));
        assertEquals(0, limiter.remaining("ip:1.2.3.4", 2));
    }

    @Test
    void fileCachePersistsAndExpires(@TempDir Path tempDir) {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-03T12:00:00Z"));
        FileCacheStore cache = new FileCacheStore(tempDir, clock);

        cache.put("user:1", "Alice", Duration.ofSeconds(10));
        assertEquals("Alice", cache.get("user:1", String.class).orElseThrow());

        clock.advance(Duration.ofSeconds(15));
        assertTrue(cache.get("user:1", String.class).isEmpty());
    }
}
