package org.xpfarm.ollama.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.xpfarm.ollama.OllamaPlugin;

final class PlayerLogManagerTest {

    private PlayerLogManager manager(int max) {
        FileConfiguration config = mock(FileConfiguration.class);
        when(config.getInt("logging.max_log_entries", 10)).thenReturn(max);
        when(config.getStringList("logging.log_types")).thenReturn(List.of("chat"));
        when(config.getBoolean("logging.include_timestamps", true)).thenReturn(false);
        OllamaPlugin plugin = mock(OllamaPlugin.class);
        when(plugin.getConfig()).thenReturn(config);
        return new PlayerLogManager(plugin);
    }

    private Player player(UUID id) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(id);
        when(p.getName()).thenReturn("Steve");
        return p;
    }

    @Test
    void keepsOnlyTheNewestEntries() {
        PlayerLogManager logs = manager(3);
        Player steve = player(UUID.randomUUID());
        for (int i = 0; i < 5; i++) {
            logs.logEvent(steve, "chat", "m" + i);
        }
        List<PlayerLogManager.LogEntry> entries = logs.getPlayerLogs(steve);
        assertEquals(3, entries.size());
        assertEquals("m2", entries.get(0).getMessage());
    }

    @Test
    void forgetDropsAPlayersEntries() {
        PlayerLogManager logs = manager(3);
        UUID id = UUID.randomUUID();
        logs.logEvent(player(id), "chat", "hi");
        logs.forget(id);
        assertEquals(0, logs.getLoggedPlayerCount());
    }

    @Test
    void concurrentWritesAndContextReadsDoNotThrow() throws Exception {
        // Async chat writes while the main thread builds prompts; with a plain ArrayList this
        // raced (ConcurrentModificationException / lost updates).
        PlayerLogManager logs = manager(50);
        Player steve = player(UUID.randomUUID());
        ConcurrentLinkedQueue<Throwable> errors = new ConcurrentLinkedQueue<>();
        AtomicBoolean stop = new AtomicBoolean();
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            threads.add(new Thread(() -> {
                try {
                    go.await();
                    for (int i = 0; i < 20_000 && !stop.get(); i++) {
                        logs.logEvent(steve, "chat", "m" + i);
                    }
                } catch (Throwable e) {
                    errors.add(e);
                }
            }));
        }
        threads.add(new Thread(() -> {
            try {
                go.await();
                for (int i = 0; i < 20_000; i++) {
                    logs.getPlayerContext(steve);
                }
            } catch (Throwable e) {
                errors.add(e);
            }
        }));
        threads.forEach(Thread::start);
        go.countDown();
        for (Thread t : threads) {
            t.join(30_000);
        }
        stop.set(true);
        assertTrue(errors.isEmpty(), () -> "concurrent access failed: " + errors.peek());
        assertEquals(50, logs.getPlayerLogs(steve).size());
    }
}
