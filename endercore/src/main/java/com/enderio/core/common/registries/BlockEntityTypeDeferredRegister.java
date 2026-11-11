package com.enderio.core.common.registries;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.PlatformTransfer;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.neoforge.NeoForgeCapabilityBridge;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class BlockEntityTypeDeferredRegister extends DeferredRegister<BlockEntityType<?>> {

    public static BlockEntityTypeDeferredRegister create(String namespace) {
        return new BlockEntityTypeDeferredRegister(namespace);
    }

    protected BlockEntityTypeDeferredRegister(String namespace) {
        super(Registries.BLOCK_ENTITY_TYPE, namespace);
    }

    // Some shortcuts
    @SafeVarargs
    public final <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> register(String name,
        BlockEntityType.BlockEntitySupplier<? extends T> factory, Supplier<Block>... validBlocks) {
        return register(name, () -> new BlockEntityType<T>(factory,
            Set.of(Arrays.stream(validBlocks).map(Supplier::get).toArray(Block[]::new))));
    }

    // Builder for complex block entities with multiple valid blocks or capabilities.
    public <T extends BlockEntity> Builder<T> builder(String name, BlockEntityType.BlockEntitySupplier<? extends T> factory) {
        return new Builder<>(name, factory);
    }

    @SafeVarargs
    public final <T extends BlockEntity> Builder<T> builder(String name, BlockEntityType.BlockEntitySupplier<? extends T> factory,
        Supplier<Block>... validBlocks) {
        return new Builder<>(name, factory, Arrays.asList(validBlocks));
    }

    @Override
    protected <I extends BlockEntityType<?>> DeferredHolder<BlockEntityType<?>, I> createHolder(ResourceKey<? extends Registry<BlockEntityType<?>>> registryKey,
        Identifier key) {
        //noinspection unchecked,rawtypes
        return (DeferredHolder<BlockEntityType<?>, I>) new BlockEntityTypeDeferredHolder(registryKey, key);
    }

    public class Builder<T extends BlockEntity> {
        private final String name;
        private final BlockEntityType.BlockEntitySupplier<? extends T> factory;
        private final List<Supplier<Block>> validBlocks = new ArrayList<>();
        private final List<Consumer<DeferredHolder<BlockEntityType<?>, BlockEntityType<T>>>> exposures = new ArrayList<>();
        private final Set<LegacyCapability<T, ?, ?>> legacyCapabilities = new HashSet<>();

        private Builder(String name, BlockEntityType.BlockEntitySupplier<? extends T> factory) {
            this.name = name;
            this.factory = factory;
        }

        private Builder(String name, BlockEntityType.BlockEntitySupplier<? extends T> factory, List<Supplier<Block>> validBlocks) {
            this.name = name;
            this.factory = factory;
            this.validBlocks.addAll(validBlocks);
        }

        public Builder<T> validBlock(Supplier<Block> validBlock) {
            validBlocks.add(validBlock);
            return this;
        }

        /**
         * Exposes an item handler through the loader's transfer API ({@link PlatformTransfer#exposeItems}).
         */
        public Builder<T> exposeItems(PlatformTransfer.SidedExposure<? super T, IItemHandler> exposure) {
            exposures.add(holder -> Services.TRANSFER.exposeItems(holder, exposure));
            return this;
        }

        /**
         * Exposes a fluid handler through the loader's transfer API ({@link PlatformTransfer#exposeFluids}).
         */
        public Builder<T> exposeFluids(PlatformTransfer.SidedExposure<? super T, IFluidHandler> exposure) {
            exposures.add(holder -> Services.TRANSFER.exposeFluids(holder, exposure));
            return this;
        }

        /**
         * Exposes energy through the loader's energy API ({@link PlatformTransfer#exposeEnergy}).
         */
        public Builder<T> exposeEnergy(PlatformTransfer.SidedExposure<? super T, IEnergyStorage> exposure) {
            exposures.add(holder -> Services.TRANSFER.exposeEnergy(holder, exposure));
            return this;
        }

        /**
         * Exposes one of Ender IO's own API types ({@link BlockLookup#registerBlockEntity}).
         */
        public <TApi, C> Builder<T> lookup(BlockLookup<TApi, C> lookup, BlockLookup.Provider<? super T, C, TApi> provider) {
            exposures.add(holder -> lookup.registerBlockEntity(holder, provider));
            return this;
        }

        /**
         * @deprecated NeoForge-only. Use {@link #exposeItems}, {@link #exposeFluids}, {@link #exposeEnergy} or
         *             {@link #lookup} with a {@link BlockLookup} from {@link Services#LOOKUPS}.
         */
        @Deprecated
        public <TCap, TContext> Builder<T> capability(BlockCapability<TCap, TContext> capability, ICapabilityProvider<? super T, TContext, TCap> provider) {
            legacyCapabilities.add(new LegacyCapability<>(capability, provider));
            return this;
        }

        public Builder<T> apply(Consumer<Builder<T>> applicator) {
            applicator.accept(this);
            return this;
        }

        public DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> build() {
            DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> holder = register(name,
                () -> new BlockEntityType<T>(factory, Set.of(validBlocks.stream().map(Supplier::get).toArray(Block[]::new))));

            for (var legacy : legacyCapabilities) {
                legacy.register(holder);
            }

            for (var exposure : exposures) {
                exposure.accept(holder);
            }

            return holder;
        }
    }

    @Deprecated
    private record LegacyCapability<T extends BlockEntity, TCap, TContext>(BlockCapability<TCap, TContext> capability,
                                                                           ICapabilityProvider<? super T, TContext, TCap> provider) {
        private void register(DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> holder) {
            NeoForgeCapabilityBridge.registerBlockEntity(holder, capability, provider);
        }
    }
}
