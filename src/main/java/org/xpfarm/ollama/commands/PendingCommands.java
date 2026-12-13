package org.xpfarm.ollama.commands;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One pending, immutable generated command per sender, waiting for {@code /ollama confirm}.
 * Taking it removes it, so a command can run at most once; it expires after a fixed time.
 */
public final class PendingCommands {

    /** Key used for the console and other non-player senders. */
    public static final UUID CONSOLE = new UUID(0L, 0L);

    public record Pending(String command, long expiresAtMillis) {}

    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
    private final long ttlMillis;

    public PendingCommands(long ttlMillis) {
        this.ttlMillis = ttlMillis;
    }

    /** Replaces any earlier pending command for this sender. */
    public void offer(UUID sender, String command, long nowMillis) {
        pending.put(sender, new Pending(command, nowMillis + ttlMillis));
    }

    /** Removes and returns the sender's pending command, or null if none or expired. */
    public Pending take(UUID sender, long nowMillis) {
        Pending p = pending.remove(sender);
        if (p == null || nowMillis > p.expiresAtMillis()) {
            return null;
        }
        return p;
    }

    public boolean cancel(UUID sender) {
        return pending.remove(sender) != null;
    }

    public void forget(UUID sender) {
        pending.remove(sender);
    }

    int size() {
        return pending.size();
    }
}
