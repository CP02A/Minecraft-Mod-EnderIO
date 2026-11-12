package com.enderio.enderio.client.content.tools;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.client.StandaloneModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Hang glider models live in {@code assets/<namespace>/models/enderio_glider/<item path>.json} and are loaded as
 * standalone models, one per glider item.
 */
public final class GliderModels {
    private static final Map<Item, StandaloneModel<QuadCollection>> KEYS = new HashMap<>();

    private GliderModels() {
    }

    /**
     * Lists the glider models and registers them; called on every model reload.
     */
    public static void register(StandaloneModel.Registrar registrar) {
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

                StandaloneModel<QuadCollection> key = ClientServices.CLIENT.standaloneQuadCollection(modelId);
                registrar.register(key);
                KEYS.put(gliderItem.get(), key);
            }
        }
    }

    @Nullable
    public static QuadCollection get(Item item) {
        StandaloneModel<QuadCollection> key = KEYS.get(item);
        if (key == null) {
            return null;
        }

        return key.get();
    }

    private static Optional<Item> findGliderForModel(Identifier rl) {
        String path = rl.getPath().substring("models/enderio_glider/".length(), rl.getPath().length() - ".json".length());
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(rl.getNamespace(), path));
    }
}
