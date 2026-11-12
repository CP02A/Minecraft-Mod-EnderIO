package com.enderio.enderio.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Calls to loader additions of vanilla classes that shared enderio code needs: NeoForge's extension methods
 * ({@code IBlockExtension}, {@code IItemStackExtension}, {@code IEntityExtension}, {@code FluidType}, ...) and a few
 * patched vanilla constructors and builders. Use {@link EnderIOServices#EXTENSIONS}.
 * <p>
 * The NeoForge implementation ({@code platform.neoforge.NeoForgePlatformExtensions}) makes exactly the call shared code
 * made before, so behaviour there is unchanged. The Fabric implementation (enderio-fabric,
 * {@code platform.fabric.FabricExtensions}) emulates NeoForge's defaults and calls Ender IO's own overrides of the
 * extension methods (the methods stay in the shared block and item classes; on Fabric they are plain methods).
 */
public interface PlatformExtensions {

    // region Blocks

    /** NeoForge: {@code IBlockStateExtension#getSoundType(level, pos, entity)}. */
    SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity);

    /** NeoForge: {@code IBlockStateExtension#getFriction(level, pos, entity)}. */
    float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity);

    /** NeoForge: {@code IBlockStateExtension#getLightEmission(level, pos)}. */
    int getLightEmission(BlockState state, BlockGetter level, BlockPos pos);

    /** NeoForge: the patched {@code BlockGetter#getLightEmission(pos)} (position-dependent light). */
    default int getLightEmission(BlockGetter level, BlockPos pos) {
        return getLightEmission(level.getBlockState(pos), level, pos);
    }

    /** NeoForge: {@code IBlockExtension#getCloneItemStack(level, pos, state, includeData, player)} (pick block). */
    ItemStack getCloneItemStack(BlockState state, LevelReader level, BlockPos pos, boolean includeData, Player player);

    /** NeoForge: {@code FireBlock#canCatchFire} (whether the block at {@code pos} is flammable on that face). */
    boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face);

    /** NeoForge: the position-aware {@code BlockParticleOption} constructor (for model data aware particles). */
    BlockParticleOption blockParticle(BlockState state, BlockPos pos);

    // endregion

    // region Items

    /** NeoForge: {@code ItemInstanceExtension#getEnchantmentLevel} (items may override it, events may change it). */
    int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment);

    /** NeoForge: {@code IItemStackExtension#getXpRepairRatio}. */
    float getXpRepairRatio(ItemStack stack);

    /** NeoForge: {@code Ingredient#isCustom}. */
    boolean isCustom(Ingredient ingredient);

    /** NeoForge: {@code TooltipFlag#hasShiftDown}; always false on a dedicated server. */
    boolean hasShiftDown(TooltipFlag flag);

    // endregion

    // region Entities and fluids

    /** NeoForge: {@code IEntityExtension#getPersistentData} (saved with the entity, not synced). */
    CompoundTag getPersistentData(Entity entity);

    /** NeoForge: {@code FluidType#getLightLevel}. */
    int getFluidLightLevel(Fluid fluid);

    /** NeoForge: {@code FluidType#getDescription}. */
    Component getFluidDescription(Fluid fluid);

    // endregion

    // region Registration and menus

    /**
     * NeoForge: a custom feature flag declared in {@code META-INF/feature_flags.json}. Loaders without custom feature
     * flags return {@code FeatureFlags.VANILLA} (the content is always enabled there).
     */
    FeatureFlag customFeatureFlag(Identifier id);

    /**
     * NeoForge: {@code CreativeModeTab.builder()} with {@code withTabsBefore(tabsBefore)} and, if requested,
     * {@code withSearchBar()}. Loaders without tab ordering or search bars ignore those two.
     */
    CreativeModeTab.Builder creativeTabBuilder(List<ResourceKey<CreativeModeTab>> tabsBefore, boolean searchBar);

    /** NeoForge: {@code Slot#setBackground} (the icon of an empty slot). Returns the slot. */
    <S extends Slot> S setSlotBackground(S slot, Identifier icon);

    // endregion
}
