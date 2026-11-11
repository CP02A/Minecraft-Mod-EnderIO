package com.enderio.enderio.tests.foundation.block;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.util.StackNBT;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.machines.alloy.AlloySmelterBlockEntity;
import com.enderio.enderio.content.machines.alloy.AlloySmelterMode;
import com.enderio.enderio.init.EIOBlockEntities;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;

import java.util.UUID;

/**
 * {@link EnderBlockEntity} bridges the 26.x {@code ValueOutput}/{@code ValueInput} save API to the
 * {@code saveAdditional(CompoundTag, Provider)}/{@code loadAdditional(CompoundTag, Provider)} overloads Ender IO's block
 * entities implement. These tests save through the vanilla entry points and load through {@link BlockEntity#loadStatic}.
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class EnderBlockEntitySaveBridgeTests {

    private static final BlockPos POS = new BlockPos(1, 2, 3);

    /**
     * Writes plain values and a registry-dependent item stack through the legacy overloads.
     */
    private static class BridgedBlockEntity extends EnderBlockEntity {
        int number;
        ItemStack stack = ItemStack.EMPTY;
        String synced = "";
        boolean loadCalled;

        BridgedBlockEntity() {
            super(EIOBlockEntities.ENCHANTER.get(), POS, EIOBlocks.ENCHANTER.get().defaultBlockState());
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putInt("Number", number);
            tag.put("Stack", StackNBT.saveOptional(registries, stack));
        }

        @Override
        protected void saveAdditionalSynced(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditionalSynced(tag, registries);
            tag.putString("Synced", synced);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            loadCalled = true;
            number = tag.getIntOr("Number", -1);
            stack = StackNBT.parseItemOptional(registries, tag.get("Stack"));
            synced = tag.getStringOr("Synced", "");
        }
    }

    @Test
    public void legacyOverloadsRoundTripThroughValueIO(MinecraftServer server) {
        var registries = server.registryAccess();

        var original = new BridgedBlockEntity();
        original.number = 42;
        original.stack = new ItemStack(Items.DIAMOND_SWORD);
        original.stack.enchant(registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        original.synced = "hello";
        original.getPersistentData().putString("OtherMod", "kept");

        CompoundTag saved = original.saveWithFullMetadata(registries);

        // The legacy tag is merged into the block entity's own tag, next to vanilla's and NeoForge's keys.
        Assertions.assertEquals(42, saved.getIntOr("Number", -1));
        Assertions.assertEquals("hello", saved.getStringOr("Synced", ""));
        Assertions.assertEquals(POS.getX(), saved.getIntOr("x", 0));
        Assertions.assertEquals("enderio:enchanter", saved.getStringOr("id", ""));

        var loaded = new BridgedBlockEntity();
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, registries, saved));

        Assertions.assertTrue(loaded.loadCalled);
        Assertions.assertEquals(42, loaded.number);
        Assertions.assertEquals("hello", loaded.synced);
        Assertions.assertTrue(ItemStack.matches(original.stack, loaded.stack), () -> "Stack lost data: " + loaded.stack);
        Assertions.assertEquals("kept", loaded.getPersistentData().getStringOr("OtherMod", ""));
    }

    @Test
    public void missingKeysLoadDefaults(MinecraftServer server) {
        var loaded = new BridgedBlockEntity();
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, server.registryAccess(), new CompoundTag()));

        Assertions.assertTrue(loaded.loadCalled);
        Assertions.assertEquals(-1, loaded.number);
        Assertions.assertTrue(loaded.stack.isEmpty());
    }

    @Test
    public void updateTagCarriesSyncedData(MinecraftServer server) {
        var original = new BridgedBlockEntity();
        original.number = 7;
        original.synced = "client";

        CompoundTag update = original.getUpdateTag(server.registryAccess());
        Assertions.assertEquals("client", update.getStringOr("Synced", ""));
        // Only synced data goes to clients.
        Assertions.assertFalse(update.contains("Number"));
    }

    @Test
    public void alloySmelterStateSurvivesSaveAndLoad(MinecraftServer server) {
        var registries = server.registryAccess();
        var state = EIOBlocks.ALLOY_SMELTER.get().defaultBlockState();
        var original = new AlloySmelterBlockEntity(POS, state);
        UUID owner = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
        // setIOMode invalidates capabilities through the level. The ephemeral server has no levels, so use a mock.
        ServerLevel level = Mockito.mock(ServerLevel.class);
        Mockito.when(level.registryAccess()).thenReturn(registries);
        original.setLevel(level);

        original.getInventory().setStackInSlot(AlloySmelterBlockEntity.INPUTS.get(0).getIndex(), new ItemStack(Items.COPPER_INGOT, 12));
        original.getInventory().setStackInSlot(AlloySmelterBlockEntity.OUTPUT.getIndex(), new ItemStack(Items.IRON_INGOT, 3));
        original.setIOMode(Direction.NORTH, IOMode.PUSH);
        original.setRedstoneControl(RedstoneControl.NEVER_ACTIVE);
        original.setMode(AlloySmelterMode.ALLOYS);
        original.setMachineOwner(owner);

        CompoundTag saved = original.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(POS, state, saved, registries);

        Assertions.assertTrue(loaded instanceof AlloySmelterBlockEntity, () -> "Loaded " + loaded);
        var smelter = (AlloySmelterBlockEntity) loaded;
        Assertions.assertTrue(ItemStack.matches(new ItemStack(Items.COPPER_INGOT, 12),
            smelter.getInventory().getStackInSlot(AlloySmelterBlockEntity.INPUTS.get(0).getIndex())));
        Assertions.assertTrue(ItemStack.matches(new ItemStack(Items.IRON_INGOT, 3),
            smelter.getInventory().getStackInSlot(AlloySmelterBlockEntity.OUTPUT.getIndex())));
        Assertions.assertEquals(IOMode.PUSH, smelter.getIOMode(Direction.NORTH));
        Assertions.assertEquals(original.getIOMode(Direction.SOUTH), smelter.getIOMode(Direction.SOUTH));
        Assertions.assertEquals(RedstoneControl.NEVER_ACTIVE, smelter.getRedstoneControl());
        Assertions.assertEquals(AlloySmelterMode.ALLOYS, smelter.getMode());
        Assertions.assertEquals(owner, smelter.getMachineOwner());
    }
}
