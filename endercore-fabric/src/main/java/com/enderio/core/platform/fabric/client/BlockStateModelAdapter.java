package com.enderio.core.platform.fabric.client;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;

/**
 * Wraps a shared, vanilla {@link BlockStateModel.Unbaked} codec as a Fabric model loading API
 * {@link CustomUnbakedBlockStateModel} codec, so shared models implement no loader interface (the Fabric counterpart
 * of the NeoForge {@code BlockStateModelAdapter}).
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
