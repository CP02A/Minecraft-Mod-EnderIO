package com.enderio.enderio.fabric.clientgametest;

import com.enderio.enderio.init.EIOItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Trinkets Updated calls of {@link FabricIntegrationsScenario}, in their own class so the scenario loads without
 * Trinkets.
 */
final class TrinketsSupport {
    private TrinketsSupport() {
    }

    /** Puts the electromagnet and the travel staff into the two {@code legs/charm} slots; returns the slot count. */
    static int fillCharmSlots(ServerPlayer player) {
        var charm = eu.pb4.trinkets.api.TrinketsApi.getAttachment(player).getInventories().values().stream()
            .filter(inventory -> "legs".equals(inventory.slotType().group()) && "charm".equals(inventory.slotType().name()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No legs/charm trinket slot on the player"));
        charm.setItem(0, new ItemStack(EIOItems.ELECTROMAGNET.get()));
        if (charm.getContainerSize() > 1) {
            charm.setItem(1, new ItemStack(EIOItems.TRAVEL_STAFF.get()));
        }
        return charm.getContainerSize();
    }
}
