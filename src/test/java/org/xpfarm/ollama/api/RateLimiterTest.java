package org.xpfarm.ollama.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

final class RateLimiterTest {

    private static final long SECOND = 1_000_000_000L;
    private final UUID player = UUID.randomUUID();

    @Test
    void allowsABurstUpToTheLimitThenRefuses() {
        RateLimiter limiter = new RateLimiter(3);
        assertTrue(limiter.tryAcquire(player, 0));
        assertTrue(limiter.tryAcquire(player, 0));
        assertTrue(limiter.tryAcquire(player, 0));
        assertFalse(limiter.tryAcquire(player, 0));
    }

    @Test
    void refillsAtTheConfiguredRate() {
        RateLimiter limiter = new RateLimiter(6); // one token every 10 s
        for (int i = 0; i < 6; i++) {
            assertTrue(limiter.tryAcquire(player, 0));
        }
        assertFalse(limiter.tryAcquire(player, 9 * SECOND));
        assertTrue(limiter.tryAcquire(player, 10 * SECOND));
    }

    @Test
    void playersHaveIndependentBuckets() {
        RateLimiter limiter = new RateLimiter(1);
        assertTrue(limiter.tryAcquire(player, 0));
        assertTrue(limiter.tryAcquire(UUID.randomUUID(), 0));
    }

    @Test
    void zeroDisablesAndConsoleIsNotLimited() {
        RateLimiter off = new RateLimiter(0);
        for (int i = 0; i < 100; i++) {
            assertTrue(off.tryAcquire(player, 0));
        }
        assertTrue(new RateLimiter(1).tryAcquire(null, 0));
    }

    @Test
    void forgetDropsTheBucket() {
        RateLimiter limiter = new RateLimiter(1);
        limiter.tryAcquire(player, 0);
        limiter.forget(player);
        assertEquals(0, limiter.trackedPlayers());
    }
}
