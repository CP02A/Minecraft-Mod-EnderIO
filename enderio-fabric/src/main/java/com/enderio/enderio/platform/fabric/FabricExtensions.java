package com.enderio.enderio.platform.fabric;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock;
import com.enderio.enderio.content.paint.block.PaintedBlock;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric stand-ins for the NeoForge extension methods shared code calls (IBlockExtension, IItemStackExtension,
 * IEntityExtension, ...). The {@code sharedSourcePatches} in {@code enderio-fabric/build.gradle.kts} point those calls
 * here. Each method has NeoForge's default behaviour and dispatches to Ender IO's own overrides where a block of ours
 * implements the hook (painted blocks and conduit bundles), so the Fabric mixins and the shared code see the same
 * values as on NeoForge.
 */
public final class FabricExtensions {
    /** NeoForge: {@code IEntityExtension#getPersistentData}. Persistent, not synced (same as NeoForge). */
    private static final AttachmentType<CompoundTag> PERSISTENT_DATA = AttachmentRegistry.create(
        EnderIO.rl("persistent_data"), builder -> builder.persistent(CompoundTag.CODEC).initializer(CompoundTag::new));

    private FabricExtensions() {
    }

    // region Blocks

    /** Whether vanilla's friction must be replaced by {@link #getFriction} (Ender IO blocks that implement it). */
    public static boolean hasPositionalFriction(Block block) {
        return block instanceof PaintedBlock || block instanceof ConduitBundleBlock;
    }

    /** Whether vanilla's sound type must be replaced by {@link #getSoundType} (Ender IO blocks that implement it). */
    public static boolean hasPositionalSound(Block block) {
        return block instanceof PaintedBlock || block instanceof ConduitBundleBlock;
    }

    /** NeoForge: {@code IBlockStateExtension#getSoundType(level, pos, entity)}. */
    public static SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        if (state.getBlock() instanceof PaintedBlock paintedBlock) {
            BlockState paint = paintedBlock.getPaintState(level, pos);
            if (paint.getBlock() != state.getBlock()) {
                return getSoundType(paint, level, pos, entity);
            }
        } else if (state.getBlock() instanceof ConduitBundleBlock bundle) {
            return bundle.getSoundType(state, level, pos, entity);
        }

        return state.getSoundType();
    }

    /** NeoForge: {@code IBlockExtension#getFriction(state, level, pos, entity)}. */
    public static float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        if (state.getBlock() instanceof PaintedBlock paintedBlock) {
            BlockState paint = paintedBlock.getPaintState(level, pos);
            if (paint.getBlock() != state.getBlock()) {
                return getFriction(paint, level, pos, entity);
            }
        } else if (state.getBlock() instanceof ConduitBundleBlock bundle) {
            return bundle.getFriction(state, level, pos, entity);
        }

        return state.getBlock().getFriction();
    }

    /**
     * NeoForge: {@code IBlockExtension#getLightEmission(state, level, pos)}. Vanilla's light engine only asks the
     * state, so position-dependent light (facades, fluid tanks) is not applied on Fabric yet.
     */
    public static int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getLightEmission();
    }

    /** NeoForge: {@code FireBlock#canCatchFire} (the block's flammability, Fabric's flammable block registry). */
    public static boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face) {
        BlockState state = level.getBlockState(pos);
        FlammableBlockRegistry.Entry entry = FlammableBlockRegistry.getDefaultInstance().get(state.getBlock());
        return entry != null && entry.getIgniteOdds() > 0;
    }

    /** NeoForge's {@code IBlockExtension#onDestroyedByPlayer} default. */
    public static boolean onDestroyedByPlayer(Level level, BlockPos pos, FluidState fluid) {
        if (level.isClientSide()) {
            return level.setBlock(pos, fluid.createLegacyBlock(), 11);
        }

        return level.removeBlock(pos, false);
    }

    // endregion

    // region Items

    /** NeoForge: {@code IItemStackExtension#getEnchantmentLevel} (no per-item override on Fabric). */
    public static int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    /** NeoForge's {@code IItemExtension#getXpRepairRatio} default. */
    public static float getXpRepairRatio(ItemStack stack) {
        return 1f;
    }

    /** NeoForge: {@code Ingredient#isCustom}. */
    public static boolean isCustom(Ingredient ingredient) {
        return ingredient.getCustomIngredient() != null;
    }

    /** NeoForge: {@code TooltipFlag#hasShiftDown}; false on a dedicated server. */
    public static boolean hasShiftDown(TooltipFlag flag) {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT && ClientAccess.hasShiftDown();
    }

    // endregion

    // region Entities and fluids

    /** NeoForge: {@code IEntityExtension#getPersistentData}, backed by an {@code enderio:persistent_data} attachment. */
    public static CompoundTag getPersistentData(Entity entity) {
        return entity.getAttachedOrCreate(PERSISTENT_DATA);
    }

    /** NeoForge: {@code FluidType#getLightLevel}. */
    public static int getFluidLightLevel(Fluid fluid) {
        return FluidVariantAttributes.getLuminance(FluidVariant.of(fluid));
    }

    /** NeoForge: {@code FluidType#getDescription}. */
    public static Component getFluidDescription(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(fluid));
    }

    // endregion

    /** Keeps client classes out of the server code path. */
    private static final class ClientAccess {
        private static boolean hasShiftDown() {
            return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        }
    }
}
