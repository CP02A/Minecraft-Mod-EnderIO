package com.enderio.enderio.client.content.conduits.model;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.content.conduits.model.modifier.ConduitModelModifiers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Block models the conduit bundle model is assembled from, loaded as standalone model parts.
 */
@EventBusSubscriber(value = Dist.CLIENT)
public class ConduitAdditionalModels {
    private static final Map<Identifier, StandaloneModelKey<BlockStateModelPart>> KEYS = new HashMap<>();

    public static final Identifier CONDUIT_CONNECTOR = loc("block/conduit_connector");
    public static final Identifier CONDUIT_FACADE_OVERLAY = loc("block/conduit_facade_overlay");
    public static final Identifier CONDUIT_CONNECTION = loc("block/conduit_connection");
    public static final Identifier CONDUIT_CORE = loc("block/conduit_core");
    public static final Identifier BOX = loc("block/box/1x1x1");
    public static final Identifier CONDUIT_CONNECTION_BOX = loc("block/conduit_connection_box");
    public static final Identifier CONDUIT_IO_IN = loc("block/io/input");
    public static final Identifier CONDUIT_IO_IN_OUT = loc("block/io/in_out");
    public static final Identifier CONDUIT_IO_OUT = loc("block/io/output");
    public static final Identifier CONDUIT_IO_REDSTONE = loc("block/io/redstone");

    private static Identifier loc(String modelName) {
        Identifier id = EnderIO.rl(modelName);
        key(id);
        return id;
    }

    private static StandaloneModelKey<BlockStateModelPart> key(Identifier id) {
        return KEYS.computeIfAbsent(id, i -> new StandaloneModelKey<>(i::toString));
    }

    /**
     * @return the baked model part, or {@code null} if it was not registered or failed to load.
     */
    @Nullable
    public static BlockStateModelPart modelOf(Identifier location) {
        StandaloneModelKey<BlockStateModelPart> key = KEYS.get(location);
        if (key == null) {
            return null;
        }

        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterStandalone event) {
        // Ensure conduit model modifiers are ready, then load all model dependencies.
        ConduitModelModifiers.init();
        ConduitModelModifiers.getAllModelDependencies().forEach(ConduitAdditionalModels::key);

        for (var entry : KEYS.entrySet()) {
            event.register(entry.getValue(), SimpleUnbakedStandaloneModel.simpleModelWrapper(entry.getKey()));
        }
    }
}
