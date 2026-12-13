package org.xpfarm.ollama.logging;

import org.xpfarm.ollama.OllamaPlugin;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages player activity logs for context generation
 */
public class PlayerLogManager {
    
    private final OllamaPlugin plugin;
    // Per-player deques are guarded by their own monitor: logEvent runs on async chat threads while
    // prompt building iterates on the main thread, so every read takes a copy under the lock.
    private final Map<UUID, Deque<LogEntry>> playerLogs;
    private final DateTimeFormatter timeFormatter;
    
    private volatile int maxLogEntries;
    private volatile Set<String> loggedEventTypes;
    private volatile boolean includeTimestamps;
    
    public PlayerLogManager(OllamaPlugin plugin) {
        this.plugin = plugin;
        this.playerLogs = new ConcurrentHashMap<>();
        this.timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        
        loadConfig();
    }
    
    private void loadConfig() {
        this.maxLogEntries = plugin.getConfig().getInt("logging.max_log_entries", 10);
        this.loggedEventTypes = Set.copyOf(plugin.getConfig().getStringList("logging.log_types"));
        this.includeTimestamps = plugin.getConfig().getBoolean("logging.include_timestamps", true);
    }
    
    public void reloadConfig() {
        loadConfig();
        plugin.debugLog("Log manager configuration reloaded");
    }
    
    /**
     * Log a player event
     * 
     * @param player The player
     * @param eventType The type of event
     * @param message The event message
     */
    public void logEvent(Player player, String eventType, String message) {
        if (!loggedEventTypes.contains(eventType)) {
            return;
        }
        
        UUID playerId = player.getUniqueId();
        Deque<LogEntry> logs = playerLogs.computeIfAbsent(playerId, k -> new ArrayDeque<>());
        
        LogEntry entry = new LogEntry(eventType, message, LocalDateTime.now());
        int max = Math.max(1, maxLogEntries);
        synchronized (logs) {
            logs.addLast(entry);
            // Keep only the most recent entries
            while (logs.size() > max) {
                logs.removeFirst();
            }
        }
        
        // Metadata only: the message may be private chat.
        plugin.debugLog("Logged event for " + player.getName() + ": " + eventType + " ("
                + (message == null ? 0 : message.length()) + " chars)");
    }
    
    /**
     * Get formatted context for a player
     * 
     * @param player The player
     * @return Formatted context string
     */
    public String getPlayerContext(Player player) {
        List<LogEntry> logs = snapshot(player.getUniqueId());
        if (logs.isEmpty()) {
            return "";
        }
        
        StringBuilder context = new StringBuilder();
        context.append("Recent activity for ").append(player.getName()).append(":\n");
        
        for (LogEntry entry : logs) {
            if (includeTimestamps) {
                context.append("[").append(entry.getTimestamp().format(timeFormatter)).append("] ");
            }
            context.append(entry.getEventType()).append(": ").append(entry.getMessage()).append("\n");
        }
        
        return context.toString();
    }
    
    /**
     * Get raw log entries for a player
     * 
     * @param player The player
     * @return List of log entries
     */
    public List<LogEntry> getPlayerLogs(Player player) {
        return snapshot(player.getUniqueId());
    }

    /** A copy of the player's entries, taken under the deque's lock. */
    public List<LogEntry> snapshot(UUID playerId) {
        Deque<LogEntry> logs = playerLogs.get(playerId);
        if (logs == null) {
            return List.of();
        }
        synchronized (logs) {
            return new ArrayList<>(logs);
        }
    }

    /** Drops a departed player's entries. */
    public void forget(UUID playerId) {
        playerLogs.remove(playerId);
    }
    
    /**
     * Clear logs for a player
     * 
     * @param player The player
     */
    public void clearPlayerLogs(Player player) {
        playerLogs.remove(player.getUniqueId());
        plugin.debugLog("Cleared logs for " + player.getName());
    }
    
    /**
     * Clear all logs
     */
    public void clearAllLogs() {
        playerLogs.clear();
        plugin.debugLog("Cleared all player logs");
    }
    
    /**
     * Get the number of logged players
     * 
     * @return Number of players with logs
     */
    public int getLoggedPlayerCount() {
        return playerLogs.size();
    }
    
    /**
     * Get total number of log entries across all players
     * 
     * @return Total log entries
     */
    public int getTotalLogEntries() {
        int total = 0;
        for (Deque<LogEntry> logs : playerLogs.values()) {
            synchronized (logs) {
                total += logs.size();
            }
        }
        return total;
    }
    
    /**
     * Log entry class
     */
    public static class LogEntry {
        private final String eventType;
        private final String message;
        private final LocalDateTime timestamp;
        
        public LogEntry(String eventType, String message, LocalDateTime timestamp) {
            this.eventType = eventType;
            this.message = message;
            this.timestamp = timestamp;
        }
        
        public String getEventType() {
            return eventType;
        }
        
        public String getMessage() {
            return message;
        }
        
        public LocalDateTime getTimestamp() {
            return timestamp;
        }
    }
}
