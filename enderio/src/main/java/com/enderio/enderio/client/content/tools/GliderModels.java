package com.enderio.enderio.client.content.tools;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Hang glider models live in {@code assets/<namespace>/models/enderio_glider/<item path>.json} and are loaded as
 * standalone models, one per glider item.
 */
public final class GliderModels {
    private static final Map<Item, StandaloneModelKey<QuadCollection>> KEYS = new HashMap<>();

    private GliderModels() {
    }

    public static void register(ModelEvent.RegisterStandalone event) {
        KEYS.clear();
        var gliderModels = Minecraft.getInstance()
                .getResourceManager()
                .listResources("models/enderio_glider", rl -> rl.getPath().endsWith(".json"))
                .keySet();

        for (Identifier gliderModelPath : gliderModels) {
            Optional<Item> gliderItem = findGliderForModel(gliderModelPath);
            if (gliderItem.isPresent()) {
                Identifier modelId = Identifier.fromNamespaceAndPath(gliderModelPath.getNamespace(),
                        gliderModelPath.getPath()
                                .substring("models/".length(), gliderModelPath.getPath().length() - ".json".length()));

                StandaloneModelKey<QuadCollection> key = new StandaloneModelKey<>(modelId::toString);
                event.register(key, SimpleUnbakedStandaloneModel.quadCollection(modelId));
                KEYS.put(gliderItem.get(), key);
            }
        }
    }

    @Nullable
    public static QuadCollection get(Item item) {
        StandaloneModelKey<QuadCollection> key = KEYS.get(item);
        if (key == null) {
            return null;
        }

        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    private static Optional<Item> findGliderForModel(Identifier rl) {
        String path = rl.getPath().substring("models/enderio_glider/".length(), rl.getPath().length() - ".json".length());
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(rl.getNamespace(), path));
    }
}
