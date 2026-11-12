package com.enderio.enderio.foundation.network;

import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.content.enderface.EnderfaceBlockEntity;
import com.enderio.enderio.content.storage.crafter.CrafterMenu;
import com.enderio.enderio.foundation.block.entity.MachineBlockEntity;
import com.enderio.enderio.foundation.network.packets.ClientboundFarmStationSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundPoweredSpawnerSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundSolarSoulPacket;
import com.enderio.enderio.foundation.network.packets.ClientboundSoulEngineSoulPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundCycleIOConfigPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundEnderfaceInteractPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundTransferItemsPacket;
import com.enderio.enderio.foundation.network.packets.ServerboundUpdateCrafterTemplatePacket;
import com.enderio.enderio.foundation.souldata.EngineSoul;
import com.enderio.enderio.foundation.souldata.FarmSoul;
import com.enderio.enderio.foundation.souldata.SolarSoul;
import com.enderio.enderio.foundation.souldata.SpawnerSoul;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class MachinePayloadHandler {
    public static class Client {
        private static final Client INSTANCE = new Client();

        public static Client getInstance() {
            return INSTANCE;
        }

        public void handlePoweredSpawnerSoul(ClientboundPoweredSpawnerSoulPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> SpawnerSoul.SPAWNER.map = packet.map());
        }

        public void handleSoulEngineSoul(ClientboundSoulEngineSoulPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> EngineSoul.ENGINE.map = packet.map());
        }

        public void handleFarmingStationSoul(ClientboundFarmStationSoulPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> FarmSoul.FARM.map = packet.map());
        }

        public void handleSolarSoul(ClientboundSolarSoulPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> SolarSoul.SOLAR.map = packet.map());
        }
    }

    public static class Server {
        private static final Server INSTANCE = new Server();

        public static Server getInstance() {
            return INSTANCE;
        }

        /**
         * How far from the player IO config changes are accepted, in blocks beyond the interaction range.
         */
        public static final double IO_CONFIG_RANGE = 16;

        public void updateCrafterTemplate(ServerboundUpdateCrafterTemplatePacket packet, IPayloadContext context) {
            context.enqueueWork(() -> updateCrafterTemplate(context.player(), packet));
        }

        /**
         * Only the crafter's nine ghost slots are written, with single items: the client decides the list's size, and
         * slots past the ghost slots are the preview slot and the player's inventory.
         */
        public static void updateCrafterTemplate(Player player, ServerboundUpdateCrafterTemplatePacket packet) {
            if (!(player.containerMenu instanceof CrafterMenu crafterMenu) || !crafterMenu.stillValid(player)) {
                return;
            }

            for (int i = 0; i < packet.recipeInputs().size() && i < CrafterMenu.INPUT_COUNT; i++) {
                ItemStack stack = packet.recipeInputs().get(i);
                crafterMenu.slots.get(CrafterMenu.INPUTS_INDEX + i).set(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
            }
        }

        public void handleCycleIOConfigPacket(ServerboundCycleIOConfigPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> cycleIOConfig(context.player(), packet));
        }

        /**
         * The IO config widget shows the machine and the blocks around it (e.g. a whole capacitor bank), so the range is
         * generous; it stops clients from loading chunks or changing machines anywhere in the level.
         */
        public static void cycleIOConfig(Player player, ServerboundCycleIOConfigPacket packet) {
            var level = player.level();
            if (!level.isLoaded(packet.pos()) || !player.isWithinBlockInteractionRange(packet.pos(), IO_CONFIG_RANGE)) {
                return;
            }

            if (level.getBlockEntity(packet.pos()) instanceof IOConfigurable ioConfigurable) {
                ioConfigurable.cycleIOMode(packet.side());
            }
        }

        public void handleEnderfaceInteract(ServerboundEnderfaceInteractPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                var pos = packet.getHitResult().getBlockPos();
                var level = context.player().level();
                // The position comes from the client: do not load chunks for it.
                if (level.isLoaded(pos) && EnderfaceBlockEntity.canPlayerInteractWithBlock(context.player(), level, pos)) {
                    var state = level.getBlockState(pos);
                    state.useWithoutItem(level, context.player(), packet.getHitResult());
                }
            });
        }

        public void handleTransferItems(ServerboundTransferItemsPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> transferItems(context.player(), packet));
        }

        /**
         * Moves items from the player's inventory into the recipe slots {@code [startslot, endslot)} of the open menu.
         * Everything the client sends is checked: the slot range must lie inside the menu, items only come from the
         * player's own inventory slots that allow pickup (not ghost, preview or machine slots), and only go into
         * non-inventory slots that accept them.
         */
        public static void transferItems(Player player, ServerboundTransferItemsPacket packet) {
            AbstractContainerMenu menu = player.containerMenu;
            if (packet.startslot() < 0 || packet.startslot() > packet.endslot() || packet.endslot() > menu.slots.size()
                || !menu.stillValid(player)) {
                return;
            }

            for (int i = packet.endslot(); i < menu.slots.size(); i++) {
                Slot invSlot = menu.getSlot(i);
                if (invSlot.container != player.getInventory() || !invSlot.mayPickup(player)) {
                    continue;
                }

                for (int j = packet.startslot(); j < packet.endslot(); j++) {
                    int relative = j - packet.startslot();
                    Slot recipeSlot = menu.getSlot(j);
                    ItemStack invStack = invSlot.getItem();

                    if (invStack.isEmpty()) {
                        break;
                    }

                    if (recipeSlot.container == player.getInventory() || !recipeSlot.mayPlace(invStack)) {
                        continue;
                    }

                    ItemStack recipeStack = recipeSlot.getItem();
                    // An empty recipe slot takes anything matching the slot's ingredient; a filled one only tops up
                    // with the same item.
                    boolean matches = recipeStack.isEmpty()
                        ? relative < packet.stacks().size()
                            && Ingredient.testOptionalIngredient(packet.stacks().get(relative), invStack)
                        : ItemStack.isSameItemSameComponents(invStack, recipeStack);

                    if (!matches) {
                        continue;
                    }

                    if (packet.maxTransfer()) {
                        int limit = Math.min(invStack.getMaxStackSize(), recipeSlot.getMaxStackSize(invStack));
                        int toTransfer = limit - recipeStack.getCount();
                        int actual = Math.min(invStack.getCount(), toTransfer);

                        if (actual <= 0) {
                            continue;
                        }

                        recipeSlot.set(invStack.copyWithCount(actual + recipeStack.getCount()));
                        invStack.shrink(actual);
                        invSlot.setChanged();
                    } else if (recipeStack.isEmpty()) {
                        recipeSlot.set(invStack.copyWithCount(1));
                        invStack.shrink(1);
                        invSlot.setChanged();
                    }
                }
            }
        }
    }
}
