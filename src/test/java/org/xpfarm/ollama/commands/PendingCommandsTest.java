package org.xpfarm.ollama.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

final class PendingCommandsTest {

    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    @Test
    void aPendingCommandRunsAtMostOnceAndOnlyForItsOwner() {
        PendingCommands pending = new PendingCommands(60_000L);
        pending.offer(alice, "time set day", 0L);
        assertNull(pending.take(bob, 1L), "another player cannot confirm it");
        assertEquals("time set day", pending.take(alice, 1L).command());
        assertNull(pending.take(alice, 2L), "taking it consumes it");
    }

    @Test
    void expiresAfterTheTtl() {
        PendingCommands pending = new PendingCommands(60_000L);
        pending.offer(alice, "time set day", 0L);
        assertNull(pending.take(alice, 60_001L));
    }

    @Test
    void cancelAndForgetClearIt() {
        PendingCommands pending = new PendingCommands(60_000L);
        pending.offer(alice, "a", 0L);
        assertTrue(pending.cancel(alice));
        assertFalse(pending.cancel(alice));
        pending.offer(alice, "a", 0L);
        pending.forget(alice);
        assertEquals(0, pending.size());
    }
}
