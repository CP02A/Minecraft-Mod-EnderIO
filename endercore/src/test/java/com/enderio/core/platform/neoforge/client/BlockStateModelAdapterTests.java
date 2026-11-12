package com.enderio.core.platform.neoforge.client;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BlockStateModelAdapterTests {

    /**
     * A plain vanilla unbaked model, as shared model code would write it.
     */
    private record TestModel(String reference) implements BlockStateModel.Unbaked {
        static final MapCodec<TestModel> MAP_CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(Codec.STRING.fieldOf("reference").forGetter(TestModel::reference)).apply(i, TestModel::new));

        @Override
        public BlockStateModel bake(ModelBaker modelBakery) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(net.minecraft.resources.Identifier.parse(reference));
        }
    }

    @Test
    public void adaptedCodecWrapsOnDecodeAndUnwrapsOnEncode() {
        MapCodec<? extends CustomUnbakedBlockStateModel> adapted = BlockStateModelAdapter.adapt(TestModel.MAP_CODEC);

        var json = new JsonObject();
        json.addProperty("reference", "minecraft:block/stone");
        CustomUnbakedBlockStateModel model = adapted.codec().parse(JsonOps.INSTANCE, json).getOrThrow();

        // The loader sees a NeoForge custom model whose codec is the adapted one ...
        assertSame(adapted, model.codec());

        // ... that forwards to the shared model.
        List<net.minecraft.resources.Identifier> dependencies = new ArrayList<>();
        model.resolveDependencies(dependencies::add);
        assertEquals(List.of(net.minecraft.resources.Identifier.parse("minecraft:block/stone")), dependencies);

        // Encoding writes the shared model's fields unchanged.
        var encoded = encode(model);
        assertTrue(encoded instanceof JsonObject);
        assertEquals(json, encoded);
    }

    @Test
    public void wrappedModelsUseTheRegisteredCodec() {
        // Registration and datagen must see the same adapted codec: NeoForge finds the "type" id by codec.
        MapCodec<? extends CustomUnbakedBlockStateModel> adapted = BlockStateModelAdapter.adapt(TestModel.MAP_CODEC);
        assertSame(adapted, BlockStateModelAdapter.adapt(TestModel.MAP_CODEC));

        CustomUnbakedBlockStateModel wrapped = NeoForgeBlockStateModels.wrap(TestModel.MAP_CODEC,
            new TestModel("minecraft:block/dirt"));
        assertSame(adapted, wrapped.codec());

        var json = new JsonObject();
        json.addProperty("reference", "minecraft:block/dirt");
        assertEquals(json, encode(wrapped));
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomUnbakedBlockStateModel> Object encode(CustomUnbakedBlockStateModel model) {
        return ((MapCodec<T>) model.codec()).codec().encodeStart(JsonOps.INSTANCE, (T) model).getOrThrow();
    }
}
