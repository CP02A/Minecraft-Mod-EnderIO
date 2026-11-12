package com.enderio.enderio.platform.fabric.compat;

import com.enderio.enderio.platform.fabric.compat.trinkets.TrinketsAccessorySlots;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Accessory slots on Fabric: what Curios provides on NeoForge ({@code CuriosCompat#getActiveCurios}), backed by
 * Trinkets Updated (mod id {@value #TRINKETS_MOD_ID}). The Fabric {@code CuriosCompat} delegates here, so the shared
 * callers (wireless charger, travel items, electromagnet) are unchanged.
 *
 * <p>Class loading: this class names no Trinkets type; {@link TrinketsAccessorySlots} only loads after the
 * {@link FabricLoader#isModLoaded} check (checked by {@code IntegrationGameTests}).</p>
 */
public final class FabricAccessorySlots {
    public static final String TRINKETS_MOD_ID = "trinkets_updated";

    private static @Nullable Boolean trinketsLoaded;

    private FabricAccessorySlots() {
    }

    /**
     * @return the stacks in the player's accessory slots (the live stacks, so callers may modify them), or empty if no
     * accessory mod is loaded.
     */
    public static Optional<List<ItemStack>> getActiveAccessories(Player player, @Nullable Predicate<ItemStack> filter) {
        if (trinketsLoaded == null) {
            trinketsLoaded = FabricLoader.getInstance().isModLoaded(TRINKETS_MOD_ID);
        }
        if (!trinketsLoaded) {
            return Optional.empty();
        }
        return Optional.of(TrinketsAccessorySlots.getEquipped(player, filter));
    }
}
