package dev.larava.cache;

import dev.larava.core.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * File-backed JSON cache store suitable for local development and single-node deployments.
 */
public final class FileCacheStore implements CacheStore {

    private record Envelope(long expiresAtEpochMillis, String payload) {}

    private final Path directory;
    private final Clock clock;

    public FileCacheStore(Path directory) {
        this(directory, Clock.systemUTC());
    }

    public FileCacheStore(Path directory, Clock clock) {
        this.directory = directory;
        this.clock = clock;
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create cache directory: " + directory, e);
        }
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        Path file = fileFor(key);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            Envelope env = Json.decode(Files.readString(file, StandardCharsets.UTF_8), Envelope.class);
            if (env.expiresAtEpochMillis() > 0 && clock.instant().toEpochMilli() >= env.expiresAtEpochMillis()) {
                Files.deleteIfExists(file);
                return Optional.empty();
            }
            return Optional.of(Json.decode(env.payload(), type));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        long expiresAt = ttl == null ? 0L : clock.instant().plus(ttl).toEpochMilli();
        Envelope env = new Envelope(expiresAt, Json.encode(value));
        try {
            Files.writeString(fileFor(key), Json.encode(env), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write cache entry: " + key, e);
        }
    }

    @Override
    public synchronized long increment(String key, long delta, Duration ttl) {
        long current = get(key, Long.class).orElse(0L);
        long next = current + delta;
        put(key, next, ttl);
        return next;
    }

    @Override
    public boolean has(String key) {
        Path file = fileFor(key);
        if (!Files.exists(file)) {
            return false;
        }
        try {
            Envelope env = Json.decode(Files.readString(file, StandardCharsets.UTF_8), Envelope.class);
            if (env.expiresAtEpochMillis() > 0 && clock.instant().toEpochMilli() >= env.expiresAtEpochMillis()) {
                Files.deleteIfExists(file);
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void forget(String key) {
        try {
            Files.deleteIfExists(fileFor(key));
        } catch (IOException ignored) {
        }
    }

    @Override
    public void flush() {
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private Path fileFor(String key) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha.digest(key.getBytes(StandardCharsets.UTF_8));
            return directory.resolve(HexFormat.of().formatHex(hash) + ".cache.json");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
