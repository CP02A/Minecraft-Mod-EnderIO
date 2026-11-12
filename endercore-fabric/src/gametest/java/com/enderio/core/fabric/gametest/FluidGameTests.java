package com.enderio.core.fabric.gametest;

import com.enderio.core.common.registries.FluidDeferredHolders;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/**
 * Phase 3c: a fluid registered through the shared {@code FluidDeferredRegister} works on Fabric (block, flow, bucket,
 * Transfer API attributes and bucket interop, behaviour hooks).
 */
public class FluidGameTests {
    private static final FluidDeferredHolders FLUID = EnderCoreGameTestMod.TEST_FLUID;
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    @GameTest
    public void fluidBlockPlacesSourceAndFlows(GameTestHelper helper) {
        // A floor so the fluid spreads sideways.
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }

        helper.setBlock(POS, FLUID.block().get());
        FluidState placed = helper.getLevel().getFluidState(helper.absolutePos(POS));
        helper.assertTrue(placed.isSource(), "placed fluid is a source");
        helper.assertValueEqual(placed.getType(), FLUID.source().get(), "placed fluid");

        helper.succeedWhen(() -> {
            FluidState flowing = helper.getLevel().getFluidState(helper.absolutePos(POS.relative(Direction.EAST)));
            helper.assertValueEqual(flowing.getType(), FLUID.flowing().get(), "neighbouring fluid");
            helper.assertValueEqual(flowing.getAmount(), 7, "neighbouring fluid amount");
        });
    }

    @GameTest
    public void fluidObjectsAreLinked(GameTestHelper helper) {
        FlowingFluid source = (FlowingFluid) FLUID.source().get();
        helper.assertValueEqual(source.getFlowing(), FLUID.flowing().get(), "flowing of source");
        helper.assertValueEqual(source.getBucket(), FLUID.bucket().get(), "bucket of source");
        helper.assertTrue(source.isSame(FLUID.flowing().get()), "source and flowing are the same fluid");
        helper.assertValueEqual(source.defaultFluidState().createLegacyBlock().getBlock(), FLUID.block().get(),
            "legacy block");
        helper.assertTrue(source.defaultFluidState().isRandomlyTicking(), "behaviour enables random ticks");
        helper.succeed();
    }

    @GameTest
    public void transferApiAttributes(GameTestHelper helper) {
        FluidVariant variant = FluidVariant.of(FLUID.source().get());
        if (!(FluidVariantAttributes.getName(variant).getContents() instanceof TranslatableContents name)) {
            throw helper.assertionException("fluid name is not translatable");
        }

        helper.assertValueEqual(name.getKey(), "fluid_type.endercore_gametest.test_fluid", "name key");
        helper.assertValueEqual(FLUID.descriptionId(), name.getKey(), "descriptionId");
        helper.assertValueEqual(FluidVariantAttributes.getLuminance(variant), 7, "luminance");
        helper.assertValueEqual(FluidVariantAttributes.getTemperature(variant), 500, "temperature");
        // NeoForge viscosity 3000 = 3x water.
        helper.assertValueEqual(FluidVariantAttributes.getViscosity(variant, helper.getLevel()),
            3 * FluidConstants.WATER_VISCOSITY, "viscosity");
        helper.assertFalse(FluidVariantAttributes.isLighterThanAir(variant), "lighter than air");
        helper.succeed();
    }

    @GameTest
    public void bucketsWorkWithTheTransferApi(GameTestHelper helper) {
        // Empty bucket + one bucket of the fluid -> the fluid's bucket (Fabric API's generic bucket storage).
        SimpleContainer container = new SimpleContainer(new ItemStack(Items.BUCKET));
        ContainerItemContext empty = ContainerItemContext.ofSingleSlot(ContainerStorage.of(container, null).getSlot(0));
        Storage<FluidVariant> emptyStorage = empty.find(FluidStorage.ITEM);
        if (emptyStorage == null) {
            throw helper.assertionException("no fluid storage for an empty bucket");
        }

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(emptyStorage.insert(FluidVariant.of(FLUID.source().get()), FluidConstants.BUCKET,
                transaction), FluidConstants.BUCKET, "inserted");
            transaction.commit();
        }

        helper.assertValueEqual(container.getItem(0).getItem(), FLUID.bucket().get(), "filled bucket");

        // And back out of the fluid's bucket.
        Storage<FluidVariant> fullStorage = empty.find(FluidStorage.ITEM);
        if (fullStorage == null) {
            throw helper.assertionException("no fluid storage for the fluid's bucket");
        }

        try (Transaction transaction = Transaction.openOuter()) {
            helper.assertValueEqual(fullStorage.extract(FluidVariant.of(FLUID.source().get()), FluidConstants.BUCKET,
                transaction), FluidConstants.BUCKET, "extracted");
            transaction.commit();
        }

        helper.assertValueEqual(container.getItem(0).getItem(), Items.BUCKET, "emptied bucket");
        helper.succeed();
    }
}
