package com.enderio.enderio.compat.curios;

import com.enderio.core.platform.Services;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class CuriosCompat {

    /**
     * @return the stacks in the player's curio slots (the live stacks, so callers may modify them), or empty if Curios
     * is not loaded.
     */
    public static Optional<List<ItemStack>> getActiveCurios(Player player, @Nullable Predicate<ItemStack> filter) {
        if (!Services.PLATFORM.isModLoaded("curios")) {
            return Optional.empty();
        }

        // Separate class so Curios classes only load when Curios is present.
        return Optional.of(Impl.getActiveCurios(player, filter));
    }

    private static final class Impl {
        private static List<ItemStack> getActiveCurios(Player player, @Nullable Predicate<ItemStack> filter) {
            List<ItemStack> result = new ArrayList<>();
            var inventory = CuriosApi.getCuriosInventory(player);
            if (inventory.isEmpty()) {
                return result;
            }

            for (var stacksHandler : inventory.get().getCurios().values()) {
                var stacks = stacksHandler.getStacks();
                for (int slot = 0; slot < stacks.getSlots(); slot++) {
                    ItemStack stack = stacks.getStackInSlot(slot);
                    if (filter == null || filter.test(stack)) {
                        result.add(stack);
                    }
                }
            }

            return result;
        }
    }
}
