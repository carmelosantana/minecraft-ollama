package org.xpfarm.ollama.companion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

final class CompanionCraftListenerTest {

    private final CompanionItem item = mock(CompanionItem.class);
    private final ItemStack charm = mock(ItemStack.class);
    private final ItemStack bread = mock(ItemStack.class);
    private final CompanionCraftListener listener = new CompanionCraftListener(item);

    CompanionCraftListenerTest() {
        when(item.isSummonItem(charm)).thenReturn(true);
        when(item.isSummonItem(bread)).thenReturn(false);
    }

    @Test
    void charmNeedsThePermission() {
        HumanEntity denied = mock(HumanEntity.class);
        HumanEntity allowed = mock(HumanEntity.class);
        when(allowed.hasPermission(CompanionPermissions.USE)).thenReturn(true);
        assertFalse(listener.allowed(denied, charm));
        assertTrue(listener.allowed(allowed, charm));
    }

    @Test
    void otherRecipesAreUntouched() {
        assertTrue(listener.allowed(mock(HumanEntity.class), bread));
    }
}
