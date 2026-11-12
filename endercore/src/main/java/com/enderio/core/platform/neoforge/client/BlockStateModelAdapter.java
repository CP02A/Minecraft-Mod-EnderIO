package com.enderio.core.platform.neoforge.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Wraps a plain vanilla {@link BlockStateModel.Unbaked} type as a NeoForge {@link CustomUnbakedBlockStateModel}, so
 * shared model code does not implement the NeoForge interface. Decoding wraps, encoding unwraps.
 * <p>
 * There is one adapter per source codec, so the adapted codec registered with NeoForge and the one a
 * {@link #wrap wrapped} model reports are the same object (NeoForge finds the type id by codec when encoding).
 */
final class BlockStateModelAdapter<T extends BlockStateModel.Unbaked> {
    private static final Map<MapCodec<?>, BlockStateModelAdapter<?>> ADAPTERS = new ConcurrentHashMap<>();

    private final MapCodec<Model> codec;

    private BlockStateModelAdapter(MapCodec<T> source) {
        this.codec = source.xmap(Model::new, Model::delegate);
    }

    static MapCodec<? extends CustomUnbakedBlockStateModel> adapt(MapCodec<? extends BlockStateModel.Unbaked> source) {
        return get(source).codec;
    }

    /**
     * @return {@code model} as a NeoForge custom model whose codec is {@link #adapt adapt(codec)}.
     */
    static <T extends BlockStateModel.Unbaked> CustomUnbakedBlockStateModel wrap(MapCodec<T> codec, T model) {
        return get(codec).new Model(model);
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockStateModel.Unbaked> BlockStateModelAdapter<T> get(MapCodec<T> source) {
        return (BlockStateModelAdapter<T>) ADAPTERS.computeIfAbsent(source, s -> new BlockStateModelAdapter<>(source));
    }

    final class Model implements CustomUnbakedBlockStateModel {
        private final T delegate;

        private Model(T delegate) {
            this.delegate = delegate;
        }

        T delegate() {
            return delegate;
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return codec;
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return delegate.bake(baker);
        }

        @Override
        public BlockStateModel.UnbakedRoot asRoot() {
            return delegate.asRoot();
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            delegate.resolveDependencies(resolver);
        }
    }
}
