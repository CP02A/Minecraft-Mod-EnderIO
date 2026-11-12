package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.compat.curios.CuriosCompat;
import com.enderio.enderio.content.tools.ElectromagnetItem;
import com.enderio.enderio.init.EIOItems;
import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Trinkets Updated part of {@link IntegrationGameTests}; only loaded when Trinkets Updated is present.
 */
final class TrinketsTestSupport {
    private TrinketsTestSupport() {
    }

    /**
     * Ender IO's {@code legs/charm} slot (enderio-fabric data/trinkets, the counterpart of the Curios "charm" slot)
     * exists on players with two slots, accepts the electromagnet and the travel staff, and its stacks reach the shared
     * callers through {@code CuriosCompat}.
     */
    static void charmSlotHoldsEnderIOItems(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        var player = helper.getPlayer();
        var attachment = TrinketsApi.getAttachment(player);
        TrinketInventory charm = attachment.getInventories().values().stream()
            .filter(inventory -> "legs".equals(inventory.slotType().group())
                && "charm".equals(inventory.slotType().name()))
            .findFirst()
            .orElseThrow(() -> helper.fail("No legs/charm trinket slot on players: "
                + attachment.getInventories().keySet()));
        if (charm.getContainerSize() != 2) {
            throw helper.fail("legs/charm has " + charm.getContainerSize() + " slots, expected 2");
        }

        ItemStack magnet = new ItemStack(EIOItems.ELECTROMAGNET.get());
        var type = charm.slotType();
        if (!type.validatorCheck(magnet, charm.getOrCreateSlotAccess(0), player)
            || !type.validatorCheck(new ItemStack(EIOItems.TRAVEL_STAFF.get()), charm.getOrCreateSlotAccess(1), player)) {
            throw helper.fail("The charm slot refuses the electromagnet or the travel staff");
        }
        if (type.validatorCheck(new ItemStack(Items.DIRT), charm.getOrCreateSlotAccess(0), player)) {
            throw helper.fail("The charm slot accepts dirt");
        }

        charm.setItem(1, magnet);
        try {
            var found = CuriosCompat.getActiveCurios(player, stack -> stack.getItem() instanceof ElectromagnetItem);
            if (found.isEmpty() || found.get().size() != 1 || found.get().getFirst() != charm.getItem(1)) {
                throw helper.fail("CuriosCompat did not return the live electromagnet stack: " + found);
            }
        } finally {
            charm.setItem(1, ItemStack.EMPTY);
        }
        vanilla.succeed();
    }
}
