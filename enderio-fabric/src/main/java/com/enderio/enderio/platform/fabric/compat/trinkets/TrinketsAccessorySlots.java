package com.enderio.enderio.platform.fabric.compat.trinkets;

import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Trinkets Updated side of {@code FabricAccessorySlots}. Only loaded when Trinkets Updated is present.
 *
 * <p>Same walk as {@code CuriosCompat.Impl} on NeoForge: every slot of every slot type (cosmetic slots are not
 * included, as Curios' cosmetic stacks are not), live stacks.</p>
 */
public final class TrinketsAccessorySlots {
    private TrinketsAccessorySlots() {
    }

    public static List<ItemStack> getEquipped(Player player, @Nullable Predicate<ItemStack> filter) {
        List<ItemStack> result = new ArrayList<>();
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment == null) {
            return result;
        }

        for (TrinketInventory inventory : attachment.getInventories().values()) {
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (filter == null || filter.test(stack)) {
                    result.add(stack);
                }
            }
        }

        return result;
    }
}
