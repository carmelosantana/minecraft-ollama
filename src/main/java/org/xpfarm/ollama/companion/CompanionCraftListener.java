package org.xpfarm.ollama.companion;

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The companion recipe is global, so this gates it on {@code ollama.llama.use}: the result is hidden
 * from players without the permission, and the craft itself is refused as a second check.
 */
public final class CompanionCraftListener implements Listener {

    private final CompanionItem item;

    public CompanionCraftListener(CompanionItem item) {
        this.item = item;
    }

    /** Pure decision: may this crafter take this result? */
    public boolean allowed(HumanEntity crafter, ItemStack result) {
        return !item.isSummonItem(result) || CompanionPermissions.canUse(crafter);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null || event.getViewers().isEmpty()) {
            return;
        }
        for (HumanEntity viewer : event.getViewers()) {
            if (!allowed(viewer, result)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!allowed(event.getWhoClicked(), event.getRecipe().getResult())) {
            event.setCancelled(true);
        }
    }
}
