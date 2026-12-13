package org.xpfarm.ollama.companion;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Llama;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.Plugin;

/**
 * Keeps companion state consistent over time: drops per-player memory on quit, unbinds an owner
 * whose companion actually died, and removes leftover owner-tagged llamas as their chunks load.
 */
public final class CompanionLifecycleListener implements Listener {

    private final Plugin plugin;
    private final CompanionRegistry registry;
    private final CompanionConversation conversation;
    private final NudgeTask nudgeTask; // may be null when nudges are disabled

    public CompanionLifecycleListener(Plugin plugin, CompanionRegistry registry,
            CompanionConversation conversation, NudgeTask nudgeTask) {
        this.plugin = plugin;
        this.registry = registry;
        this.conversation = conversation;
        this.nudgeTask = nudgeTask;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        conversation.forget(id);
        if (nudgeTask != null) {
            nudgeTask.forget(id);
        }
    }

    /** A companion that really died (e.g. /kill) releases its owner's binding; no charm is returned. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Llama llama)) {
            return;
        }
        UUID ownerId = registry.ownerOf(llama);
        if (ownerId == null) {
            return;
        }
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null && llama.getUniqueId().equals(registry.companionOf(owner))) {
            registry.unbind(owner);
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (!(e instanceof Llama llama)) {
                continue; // cheap filter first; most loaded entities are not llamas
            }
            UUID ownerId = registry.ownerOf(llama);
            if (ownerId == null) {
                continue;
            }
            Player owner = Bukkit.getPlayer(ownerId);
            CompanionReconciler.Verdict verdict = CompanionReconciler.onLoad(llama.getUniqueId(),
                    owner != null, owner == null ? null : registry.companionOf(owner));
            if (verdict == CompanionReconciler.Verdict.REMOVE) {
                // Remove a tick later rather than mid-load.
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (llama.isValid()) {
                        llama.remove();
                    }
                });
            }
        }
    }
}
