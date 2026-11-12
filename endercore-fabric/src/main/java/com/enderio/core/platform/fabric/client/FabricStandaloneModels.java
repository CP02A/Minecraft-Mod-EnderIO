package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.client.StandaloneModel;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedExtraModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Standalone models on Fabric: model loading API extra models ({@link ExtraModelKey} + {@link SimpleUnbakedExtraModel}).
 * One {@link ModelLoadingPlugin} runs the {@code onRegisterStandaloneModels} callbacks on every model (re)load, as
 * NeoForge's {@code ModelEvent.RegisterStandalone}. The bake functions are NeoForge's
 * {@code SimpleUnbakedStandaloneModel.simpleModelWrapper}/{@code quadCollection}.
 */
final class FabricStandaloneModels {
    private static final List<Consumer<StandaloneModel.Registrar>> CALLBACKS = new CopyOnWriteArrayList<>();
    private static boolean pluginRegistered;

    private FabricStandaloneModels() {
    }

    static synchronized void onRegister(Consumer<StandaloneModel.Registrar> callback) {
        if (!pluginRegistered) {
            pluginRegistered = true;
            ModelLoadingPlugin.register(context -> {
                for (Consumer<StandaloneModel.Registrar> registrar : CALLBACKS) {
                    registrar.accept(model -> ((Model<?>) model).register(context));
                }
            });
        }
        CALLBACKS.add(callback);
    }

    static StandaloneModel<BlockStateModelPart> blockModelPart(Identifier modelId) {
        return new Model<>(modelId, new SimpleUnbakedExtraModel<>(modelId,
            (model, baker) -> SimpleModelWrapper.bake(baker, modelId, BlockModelRotation.IDENTITY)));
    }

    static StandaloneModel<QuadCollection> quadCollection(Identifier modelId) {
        return new Model<>(modelId, new SimpleUnbakedExtraModel<>(modelId,
            (model, baker) -> model.bakeTopGeometry(model.getTopTextureSlots(), baker, BlockModelRotation.IDENTITY)));
    }

    private record Model<T>(Identifier modelId, ExtraModelKey<T> key, UnbakedExtraModel<T> unbaked)
        implements StandaloneModel<T> {

        Model(Identifier modelId, UnbakedExtraModel<T> unbaked) {
            this(modelId, ExtraModelKey.create(modelId::toString), unbaked);
        }

        void register(ModelLoadingPlugin.Context context) {
            context.addModel(key, unbaked);
        }

        @Override
        @Nullable
        public T get() {
            return Minecraft.getInstance().getModelManager().getModel(key);
        }
    }
}
