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
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.entity.BlockEntity;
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

        public void updateCrafterTemplate(ServerboundUpdateCrafterTemplatePacket packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player().containerMenu instanceof CrafterMenu crafterMenu) {
                    for (int i = 0; i < packet.recipeInputs().size(); i++) {
                        crafterMenu.slots.get(CrafterMenu.INPUTS_INDEX + i).set(packet.recipeInputs().get(i));
                    }
                }
            });
        }

        public void handleCycleIOConfigPacket(ServerboundCycleIOConfigPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                var level = context.player().level();
                BlockEntity be = level.getBlockEntity(packet.pos());

                if (be instanceof IOConfigurable ioConfigurable) {
                    ioConfigurable.cycleIOMode(packet.side());
                }
            });
        }

        public void handleEnderfaceInteract(ServerboundEnderfaceInteractPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                var pos = packet.getHitResult().getBlockPos();
                var level = context.player().level();
                if (EnderfaceBlockEntity.canPlayerInteractWithBlock(context.player(), level, pos)) {
                    var state = level.getBlockState(pos);
                    state.useWithoutItem(level, context.player(), packet.getHitResult());
                }
            });
        }

        public void handleTransferItems(ServerboundTransferItemsPacket packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                AbstractContainerMenu menu = context.player().containerMenu;
                for (int i = packet.endslot(); i < menu.slots.size(); i++) {
                    Slot invSlot = menu.getSlot(i);

                    for (int j = packet.startslot(); j < packet.endslot(); j++) {
                        int relative = j - packet.startslot();
                        Slot recipeSlot = menu.getSlot(j);
                        ItemStack invStack = invSlot.getItem();

                        if (invStack.isEmpty()) {
                            break;
                        }

                        ItemStack recipeStack = recipeSlot.getItem();
                        // An empty recipe slot takes anything matching the slot's ingredient; a filled one only tops up
                        // with the same item.
                        boolean matches = recipeStack.isEmpty()
                            ? relative < packet.stacks().size()
                                && Ingredient.testOptionalIngredient(packet.stacks().get(relative), invStack)
                                && recipeSlot.mayPlace(invStack)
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
            });
        }
    }
}
