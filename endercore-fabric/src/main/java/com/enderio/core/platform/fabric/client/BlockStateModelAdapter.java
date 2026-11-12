package com.enderio.core.platform.fabric.client;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wraps a shared, vanilla {@link BlockStateModel.Unbaked} codec as a Fabric model loading API
 * {@link CustomUnbakedBlockStateModel} codec, so shared models implement no loader interface (the Fabric counterpart
 * of the NeoForge {@code BlockStateModelAdapter}). Baked {@code LevelAwareBlockStateModel}s are wrapped in
 * {@link FabricLevelAwareBlockStateModel}, which renders them with the level.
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
            return FabricLevelAwareBlockStateModel.wrap(delegate.bake(baker));
        }

        @Override
        public BlockStateModel.UnbakedRoot asRoot() {
            BlockStateModel.UnbakedRoot root = delegate.asRoot();
            if (root instanceof BlockStateModel.SimpleCachedUnbakedRoot) {
                // The vanilla default (bakes delegate.bake once); bake through this adapter instead.
                return new BlockStateModel.SimpleCachedUnbakedRoot(this);
            }
            return new BlockStateModel.UnbakedRoot() {
                @Override
                public BlockStateModel bake(BlockState state, ModelBaker baker) {
                    return FabricLevelAwareBlockStateModel.wrap(root.bake(state, baker));
                }

                @Override
                public Object visualEqualityGroup(BlockState state) {
                    return root.visualEqualityGroup(state);
                }

                @Override
                public void resolveDependencies(ResolvableModel.Resolver resolver) {
                    root.resolveDependencies(resolver);
                }
            };
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            delegate.resolveDependencies(resolver);
        }
    }
}
