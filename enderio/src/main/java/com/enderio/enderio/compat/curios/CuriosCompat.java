package com.enderio.enderio.compat.curios;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

// TODO(26.3): Curios has no 26.3 release yet. Restore the integration once it does.
public class CuriosCompat {
    public static Optional<List<ItemStack>> getActiveCurios(Player player, @Nullable Predicate<ItemStack> filter) {
        return Optional.empty();
    }
}
