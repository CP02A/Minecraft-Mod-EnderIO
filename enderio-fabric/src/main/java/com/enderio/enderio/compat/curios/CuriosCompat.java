package com.enderio.enderio.compat.curios;

import com.enderio.enderio.platform.fabric.compat.FabricAccessorySlots;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * enderio-fabric replacement of the shared Curios integration (Curios has no Fabric build, so the shared
 * {@code compat.curios} is left out). Same signature as the shared class, so the shared callers (wireless charger,
 * travel items, electromagnet) are unchanged; the accessory slots come from Trinkets Updated through
 * {@link FabricAccessorySlots}.
 */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    /**
     * @return the stacks in the player's accessory slots (the live stacks, so callers may modify them), or empty if
     * Trinkets Updated is not loaded.
     */
    public static Optional<List<ItemStack>> getActiveCurios(Player player, @Nullable Predicate<ItemStack> filter) {
        return FabricAccessorySlots.getActiveAccessories(player, filter);
    }
}
