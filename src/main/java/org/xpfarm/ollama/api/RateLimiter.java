package org.xpfarm.ollama.api;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player token bucket for {@code performance.rate_limit} (requests per minute). A bucket holds
 * up to {@code perMinute} tokens and refills continuously at {@code perMinute} per 60 seconds, so a
 * player can burst up to the limit and then sustain the limit. A limit of zero or less disables it.
 */
public final class RateLimiter {

    private static final double NANOS_PER_MINUTE = 60_000_000_000d;

    private final Map<UUID, Bucket> buckets = new ConcurrentHashMap<>();
    private volatile int perMinute;

    public RateLimiter(int perMinute) {
        this.perMinute = perMinute;
    }

    public void setPerMinute(int perMinute) {
        this.perMinute = perMinute;
        buckets.clear();
    }

    public boolean tryAcquire(UUID player, long nowNanos) {
        int limit = perMinute;
        if (limit <= 0 || player == null) {
            return true;
        }
        Bucket bucket = buckets.computeIfAbsent(player, k -> new Bucket(limit, nowNanos));
        synchronized (bucket) {
            double elapsed = Math.max(0L, nowNanos - bucket.lastNanos);
            bucket.tokens = Math.min(limit, bucket.tokens + elapsed * limit / NANOS_PER_MINUTE);
            bucket.lastNanos = nowNanos;
            if (bucket.tokens >= 1d) {
                bucket.tokens -= 1d;
                return true;
            }
            return false;
        }
    }

    public void forget(UUID player) {
        buckets.remove(player);
    }

    int trackedPlayers() {
        return buckets.size();
    }

    private static final class Bucket {
        double tokens;
        long lastNanos;

        Bucket(int tokens, long nowNanos) {
            this.tokens = tokens;
            this.lastNanos = nowNanos;
        }
    }
}
