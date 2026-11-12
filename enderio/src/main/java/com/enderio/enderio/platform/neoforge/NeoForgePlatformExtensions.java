package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.platform.PlatformExtensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlags;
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
 * NeoForge: each method is the NeoForge call shared code made before it went through
 * {@link com.enderio.enderio.platform.EnderIOServices#EXTENSIONS}.
 */
public final class NeoForgePlatformExtensions implements PlatformExtensions {

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return state.getSoundType(level, pos, entity);
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return state.getFriction(level, pos, entity);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getLightEmission(level, pos);
    }

    @Override
    public int getLightEmission(BlockGetter level, BlockPos pos) {
        return level.getLightEmission(pos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, LevelReader level, BlockPos pos, boolean includeData,
        Player player) {
        return state.getBlock().getCloneItemStack(level, pos, state, includeData, player);
    }

    @Override
    public boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face) {
        // FireBlock#canCatchFire
        return level.getBlockState(pos).isFlammable(level, pos, face);
    }

    @Override
    public BlockParticleOption blockParticle(BlockState state, BlockPos pos) {
        return new BlockParticleOption(ParticleTypes.BLOCK, state, pos);
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return stack.getEnchantmentLevel(enchantment);
    }

    @Override
    public float getXpRepairRatio(ItemStack stack) {
        return stack.getXpRepairRatio();
    }

    @Override
    public boolean isCustom(Ingredient ingredient) {
        return ingredient.isCustom();
    }

    @Override
    public boolean hasShiftDown(TooltipFlag flag) {
        return flag.hasShiftDown();
    }

    @Override
    public CompoundTag getPersistentData(Entity entity) {
        return entity.getPersistentData();
    }

    @Override
    public int getFluidLightLevel(Fluid fluid) {
        return fluid.getFluidType().getLightLevel();
    }

    @Override
    public Component getFluidDescription(Fluid fluid) {
        return fluid.getFluidType().getDescription();
    }

    @Override
    public FeatureFlag customFeatureFlag(Identifier id) {
        return FeatureFlags.REGISTRY.getFlag(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public CreativeModeTab.Builder creativeTabBuilder(List<ResourceKey<CreativeModeTab>> tabsBefore,
        boolean searchBar) {
        CreativeModeTab.Builder builder = CreativeModeTab.builder();
        if (!tabsBefore.isEmpty()) {
            builder.withTabsBefore(tabsBefore.toArray(ResourceKey[]::new));
        }

        if (searchBar) {
            builder.withSearchBar();
        }

        return builder;
    }

    @Override
    public <S extends Slot> S setSlotBackground(S slot, Identifier icon) {
        slot.setBackground(icon);
        return slot;
    }
}
