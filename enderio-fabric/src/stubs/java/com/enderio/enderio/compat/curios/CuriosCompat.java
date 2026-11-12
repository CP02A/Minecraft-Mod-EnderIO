package com.enderio.enderio.compat.curios;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * enderio-fabric stand-in for the Curios integration (excluded; Curios has no Fabric build). Phase 10 replaces it with
 * an accessory-slot interface backed by Trinkets Updated. Same signature as the shared class.
 */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    public static Optional<List<ItemStack>> getActiveCurios(Player player, @Nullable Predicate<ItemStack> filter) {
        return Optional.empty();
    }
}
