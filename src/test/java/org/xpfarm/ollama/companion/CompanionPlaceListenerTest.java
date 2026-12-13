package org.xpfarm.ollama.companion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

final class CompanionPlaceListenerTest {

    @Test
    void aBoundCompanionCountsEvenWhenItsChunkIsUnloaded() {
        // Before 0.4.1 an unresolvable UUID (unloaded chunk) read as "no companion", so summoning
        // again overwrote the binding and left the old persistent llama behind.
        CompanionRegistry registry = mock(CompanionRegistry.class);
        Player player = mock(Player.class);
        when(registry.companionOf(player)).thenReturn(UUID.randomUUID());
        CompanionPlaceListener listener = new CompanionPlaceListener(null, null, null, registry);
        assertTrue(listener.hasBoundCompanion(player));
    }

    @Test
    void noCompanionWhenUnbound() {
        CompanionRegistry registry = mock(CompanionRegistry.class);
        Player player = mock(Player.class);
        when(registry.companionOf(player)).thenReturn(null);
        CompanionPlaceListener listener = new CompanionPlaceListener(null, null, null, registry);
        assertFalse(listener.hasBoundCompanion(player));
    }

    @Test
    void summonIsRefusedWhileBoundAndNothingIsSpawned() {
        Fixture f = new Fixture(true);
        when(f.registry.companionOf(f.player)).thenReturn(UUID.randomUUID());
        f.listener.onPlace(f.event);
        verify(f.entity, never()).summon(any(), any());
    }

    @Test
    void summonIsRefusedWithoutThePermission() {
        Fixture f = new Fixture(false);
        when(f.registry.companionOf(f.player)).thenReturn(null);
        f.listener.onPlace(f.event);
        verify(f.entity, never()).summon(any(), any());
        verify(f.event).setCancelled(true);
    }

    private static final class Fixture {
        final CompanionRegistry registry = mock(CompanionRegistry.class);
        final CompanionItem item = mock(CompanionItem.class);
        final CompanionEntity entity = mock(CompanionEntity.class);
        final Player player = mock(Player.class);
        final PlayerInteractEvent event = mock(PlayerInteractEvent.class);
        final CompanionPlaceListener listener = new CompanionPlaceListener(null, item, entity, registry);

        Fixture(boolean permitted) {
            ItemStack charm = mock(ItemStack.class);
            when(event.getHand()).thenReturn(EquipmentSlot.HAND);
            when(event.getAction()).thenReturn(Action.RIGHT_CLICK_AIR);
            when(event.getItem()).thenReturn(charm);
            when(event.getPlayer()).thenReturn(player);
            when(item.isSummonItem(charm)).thenReturn(true);
            when(player.hasPermission(CompanionPermissions.USE)).thenReturn(permitted);
        }
    }
}
