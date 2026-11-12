package com.enderio.enderio.platform.fabric;

import com.enderio.core.platform.fabric.FabricFeatureFlags;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.paint.block.PaintedBlock;
import com.enderio.enderio.platform.PlatformExtensions;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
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

import java.lang.invoke.MethodHandle;
import java.util.List;

/**
 * Fabric implementation of {@link PlatformExtensions} (listed in {@code META-INF/services}), and the static hooks the
 * Fabric mixins and event listeners call.
 * <p>
 * NeoForge's extension methods do not exist on Fabric. Each method here has NeoForge's default behaviour and calls
 * Ender IO's own override of the extension method where a shared class has one ({@link ExtensionOverride}), so shared
 * code, the mixins and vanilla see the same values as on NeoForge. Painted blocks get their friction and sound from
 * the paint (NeoForge: {@code platform.neoforge.mixin.PaintedBlockExtensionMixin}).
 */
public final class FabricExtensions implements PlatformExtensions {
    /** NeoForge: {@code IEntityExtension#getPersistentData}. Persistent, not synced (same as NeoForge). */
    private static final AttachmentType<CompoundTag> PERSISTENT_DATA = AttachmentRegistry.create(
        EnderIO.rl("persistent_data"), builder -> builder.persistent(CompoundTag.CODEC).initializer(CompoundTag::new));

    // region Extension method overrides in shared classes

    private static final ExtensionOverride SOUND_TYPE = new ExtensionOverride("getSoundType", SoundType.class,
        BlockState.class, LevelReader.class, BlockPos.class, Entity.class);
    private static final ExtensionOverride FRICTION = new ExtensionOverride("getFriction", float.class,
        BlockState.class, LevelReader.class, BlockPos.class, Entity.class);
    private static final ExtensionOverride LIGHT_EMISSION = new ExtensionOverride("getLightEmission", int.class,
        BlockState.class, BlockGetter.class, BlockPos.class);
    private static final ExtensionOverride CLONE_ITEM_STACK = new ExtensionOverride("getCloneItemStack",
        ItemStack.class, LevelReader.class, BlockPos.class, BlockState.class, boolean.class, Player.class);
    private static final ExtensionOverride DESTROYED_BY_PLAYER = new ExtensionOverride("onDestroyedByPlayer",
        boolean.class, BlockState.class, Level.class, BlockPos.class, Player.class, ItemStack.class, boolean.class,
        FluidState.class);
    private static final ExtensionOverride NEIGHBOR_CHANGE = new ExtensionOverride("onNeighborChange", void.class,
        BlockState.class, LevelReader.class, BlockPos.class, BlockPos.class);
    private static final ExtensionOverride PLACE_SOUND = new ExtensionOverride("getPlaceSound", SoundEvent.class,
        BlockState.class, Level.class, BlockPos.class, Player.class);
    private static final ExtensionOverride LANDING_EFFECTS = new ExtensionOverride("addLandingEffects", boolean.class,
        BlockState.class, ServerLevel.class, BlockPos.class, BlockState.class, LivingEntity.class, int.class);

    // endregion

    /** Called by the entry point so the attachment type is registered during mod initialisation. */
    static void init() {
    }

    // region Blocks (static hooks)

    /** Whether vanilla's friction must be replaced by {@link #friction}. */
    public static boolean hasPositionalFriction(Block block) {
        return block instanceof PaintedBlock || FRICTION.isOverriddenBy(block);
    }

    /** Whether vanilla's sound type must be replaced by {@link #soundType}. */
    public static boolean hasPositionalSound(Block block) {
        return block instanceof PaintedBlock || SOUND_TYPE.isOverriddenBy(block);
    }

    /** Whether vanilla's light emission must be replaced by {@link #lightEmission} (light engine mixins). */
    public static boolean hasPositionalLight(Block block) {
        return LIGHT_EMISSION.isOverriddenBy(block);
    }

    /** NeoForge: {@code IBlockStateExtension#getSoundType(level, pos, entity)}. */
    public static SoundType soundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        Block block = state.getBlock();
        MethodHandle override = SOUND_TYPE.handle(block);
        if (override != null) {
            try {
                return (SoundType) override.invoke(block, state, level, pos, entity);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        if (block instanceof PaintedBlock paintedBlock) {
            BlockState paint = paintedBlock.getPaintState(level, pos);
            if (paint.getBlock() != block) {
                return soundType(paint, level, pos, entity);
            }
        }

        return state.getSoundType();
    }

    /** NeoForge: {@code IBlockStateExtension#getFriction(level, pos, entity)}. */
    public static float friction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        Block block = state.getBlock();
        MethodHandle override = FRICTION.handle(block);
        if (override != null) {
            try {
                return (float) override.invoke(block, state, level, pos, entity);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        if (block instanceof PaintedBlock paintedBlock) {
            BlockState paint = paintedBlock.getPaintState(level, pos);
            if (paint.getBlock() != block) {
                return friction(paint, level, pos, entity);
            }
        }

        return block.getFriction();
    }

    /** NeoForge: {@code IBlockStateExtension#getLightEmission(level, pos)}. */
    public static int lightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        Block block = state.getBlock();
        MethodHandle override = LIGHT_EMISSION.handle(block);
        if (override != null) {
            try {
                return (int) override.invoke(block, state, level, pos);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        return state.getLightEmission();
    }

    /** Whether the block has a player-aware pick block result ({@link #cloneItemStack}). */
    public static boolean hasPlayerCloneItemStack(Block block) {
        return CLONE_ITEM_STACK.isOverriddenBy(block);
    }

    /** NeoForge: {@code IBlockExtension#getCloneItemStack(level, pos, state, includeData, player)}. */
    public static ItemStack cloneItemStack(BlockState state, LevelReader level, BlockPos pos, boolean includeData,
        Player player) {
        Block block = state.getBlock();
        MethodHandle override = CLONE_ITEM_STACK.handle(block);
        if (override != null) {
            try {
                return (ItemStack) override.invoke(block, level, pos, state, includeData, player);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        return state.getCloneItemStack(level, pos, includeData);
    }

    /** Whether the block decides itself how a player removes it ({@link #destroyedByPlayer}). */
    public static boolean hasDestroyedByPlayer(Block block) {
        return DESTROYED_BY_PLAYER.isOverriddenBy(block);
    }

    /**
     * NeoForge: {@code IBlockExtension#onDestroyedByPlayer}, which replaces {@code Level#removeBlock} when a player
     * breaks a block. Returns whether the block was removed (then the block drops its items).
     */
    public static boolean destroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
        ItemStack tool, boolean willHarvest, FluidState fluid) {
        Block block = state.getBlock();
        MethodHandle override = DESTROYED_BY_PLAYER.handle(block);
        if (override != null) {
            try {
                return (boolean) override.invoke(block, state, level, pos, player, tool, willHarvest, fluid);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        if (level.isClientSide()) {
            return level.setBlock(pos, fluid.createLegacyBlock(), Block.UPDATE_ALL_IMMEDIATE);
        }

        return level.removeBlock(pos, false);
    }

    /**
     * NeoForge: {@code IBlockExtension#addLandingEffects}, called on the server where an entity lands after a fall
     * ({@code LivingEntity#checkFallDamage}, {@code LivingEntityLandingEffectsMixin}). True: the block sent its own
     * particles and vanilla's are skipped. False (NeoForge's default) for blocks without an override.
     */
    public static boolean landingEffects(BlockState state, ServerLevel level, BlockPos pos, BlockState onState,
        LivingEntity entity, int particles) {
        Block block = state.getBlock();
        MethodHandle override = LANDING_EFFECTS.handle(block);
        if (override == null) {
            return false;
        }

        try {
            return (boolean) override.invoke(block, state, level, pos, onState, entity, particles);
        } catch (Throwable t) {
            throw ExtensionOverride.rethrow(t);
        }
    }

    /**
     * NeoForge: {@code IBlockExtension#onNeighborChange}, called for the blocks around a block whose block entity
     * changed ({@code Level#updateNeighbourForOutputSignal}). No-op for blocks without an override.
     */
    public static void neighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        Block block = state.getBlock();
        MethodHandle override = NEIGHBOR_CHANGE.handle(block);
        if (override != null) {
            try {
                override.invoke(block, state, level, pos, neighbor);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }
    }

    /**
     * NeoForge: {@code BlockItem#getPlaceSound(state, level, pos, player)}: the item's override, else the
     * position-aware sound type's place sound. Null if neither the item nor the block changes vanilla's sound.
     */
    public static @Nullable SoundEvent placeSound(BlockItem item, BlockState state, Level level, BlockPos pos,
        @Nullable Player player) {
        MethodHandle override = PLACE_SOUND.handle(item);
        if (override != null) {
            try {
                return (SoundEvent) override.invoke(item, state, level, pos, player);
            } catch (Throwable t) {
                throw ExtensionOverride.rethrow(t);
            }
        }

        return hasPositionalSound(state.getBlock()) ? soundType(state, level, pos, player).getPlaceSound() : null;
    }

    // endregion

    // region PlatformExtensions

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return soundType(state, level, pos, entity);
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return friction(state, level, pos, entity);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return lightEmission(state, level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, LevelReader level, BlockPos pos, boolean includeData,
        Player player) {
        return cloneItemStack(state, level, pos, includeData, player);
    }

    /** NeoForge: {@code FireBlock#canCatchFire} (the block's flammability, Fabric's flammable block registry). */
    @Override
    public boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face) {
        BlockState state = level.getBlockState(pos);
        FlammableBlockRegistry.Entry entry = FlammableBlockRegistry.getDefaultInstance().get(state.getBlock());
        return entry != null && entry.getIgniteOdds() > 0;
    }

    /** Fabric's block particles have no position (no model data). */
    @Override
    public BlockParticleOption blockParticle(BlockState state, BlockPos pos) {
        return new BlockParticleOption(ParticleTypes.BLOCK, state);
    }

    /** No per-item override or event on Fabric: the stack's enchantments. */
    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    /** NeoForge's {@code IItemExtension#getXpRepairRatio} default (no Ender IO item overrides it). */
    @Override
    public float getXpRepairRatio(ItemStack stack) {
        return 1f;
    }

    @Override
    public boolean isCustom(Ingredient ingredient) {
        return ingredient.getCustomIngredient() != null;
    }

    @Override
    public boolean hasShiftDown(TooltipFlag flag) {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT && ClientAccess.hasShiftDown();
    }

    /** Backed by an {@code enderio:persistent_data} attachment. */
    @Override
    public CompoundTag getPersistentData(Entity entity) {
        return entity.getAttachedOrCreate(PERSISTENT_DATA);
    }

    @Override
    public int getFluidLightLevel(Fluid fluid) {
        return FluidVariantAttributes.getLuminance(FluidVariant.of(fluid));
    }

    @Override
    public Component getFluidDescription(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(fluid));
    }

    /**
     * As on NeoForge: the custom flag from {@code META-INF/feature_flags.json}, which endercore-fabric adds to
     * vanilla's registry ({@code custom."endercore:feature_flags"} in {@code fabric.mod.json}). The flagged content is
     * off unless the world enables the flag (feature packs, see {@code EnderIOFabric}).
     */
    @Override
    public FeatureFlag customFeatureFlag(Identifier id) {
        return FabricFeatureFlags.get(id);
    }

    /** Fabric's builder (tab ordering and the search bar are NeoForge features). */
    @Override
    public CreativeModeTab.Builder creativeTabBuilder(List<ResourceKey<CreativeModeTab>> tabsBefore,
        boolean searchBar) {
        return FabricCreativeModeTab.builder();
    }

    // endregion

    /** Keeps client classes out of the server code path. */
    private static final class ClientAccess {
        private static boolean hasShiftDown() {
            return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        }
    }
}
