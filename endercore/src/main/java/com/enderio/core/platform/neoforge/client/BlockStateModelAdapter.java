package com.enderio.core.platform.neoforge.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

/**
 * Wraps a plain vanilla {@link BlockStateModel.Unbaked} type as a NeoForge {@link CustomUnbakedBlockStateModel}, so
 * shared model code does not implement the NeoForge interface. Decoding wraps, encoding unwraps.
 */
final class BlockStateModelAdapter<T extends BlockStateModel.Unbaked> {
    private final MapCodec<Model> codec;

    private BlockStateModelAdapter(MapCodec<T> source) {
        this.codec = source.xmap(Model::new, Model::delegate);
    }

    static MapCodec<? extends CustomUnbakedBlockStateModel> adapt(MapCodec<? extends BlockStateModel.Unbaked> source) {
        return create(source).codec;
    }

    private static <T extends BlockStateModel.Unbaked> BlockStateModelAdapter<T> create(MapCodec<T> source) {
        return new BlockStateModelAdapter<>(source);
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
