package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.client.PlatformClient;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SkullBlock;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Client hooks Fabric API has no event for; called from endercore's client mixins
 * ({@code com.enderio.core.platform.fabric.mixin.client}), at the points where NeoForge fires its events.
 */
public final class FabricClientHooks {
    static final List<PlatformClient.MouseScrollHandler> MOUSE_SCROLL = new CopyOnWriteArrayList<>();
    static final List<BiConsumer<Player, ClientInput>> MOVEMENT_INPUT = new CopyOnWriteArrayList<>();
    static final List<BiConsumer<? super Avatar, ? super AvatarRenderState>> AVATAR_RENDER_STATE =
        new CopyOnWriteArrayList<>();
    static final Map<SkullBlock.Type, SkullModelFactory> SKULL_MODELS = new ConcurrentHashMap<>();

    private FabricClientHooks() {
    }

    record SkullModelFactory(ModelLayerLocation location, Function<ModelPart, SkullModelBase> factory) {
    }

    /**
     * {@code MouseHandler#onScroll}, no screen open, before the spectator menu / hotbar handle the wheel (NeoForge
     * {@code InputEvent.MouseScrollingEvent}).
     *
     * @return true to consume the scroll.
     */
    public static boolean onMouseScroll(double deltaX, double deltaY) {
        boolean consumed = false;
        for (PlatformClient.MouseScrollHandler handler : MOUSE_SCROLL) {
            // As NeoForge's cancellable event: the first handler that consumes the scroll stops the later ones.
            if (handler.onScroll(deltaX, deltaY)) {
                consumed = true;
                break;
            }
        }
        return consumed;
    }

    /**
     * {@code LocalPlayer#aiStep} right after {@code input.tick()} (NeoForge {@code MovementInputUpdateEvent}).
     */
    public static void onMovementInputUpdate(Player player, ClientInput input) {
        for (BiConsumer<Player, ClientInput> callback : MOVEMENT_INPUT) {
            callback.accept(player, input);
        }
    }

    /**
     * End of {@code AvatarRenderer#extractRenderState} (NeoForge render state modifiers).
     */
    public static void onExtractAvatarRenderState(Avatar avatar, AvatarRenderState renderState) {
        for (BiConsumer<? super Avatar, ? super AvatarRenderState> modifier : AVATAR_RENDER_STATE) {
            modifier.accept(avatar, renderState);
        }
    }

    /**
     * {@code SkullBlockRenderer#createModel} for skull types registered with {@code registerSkullModel}.
     *
     * @return the model, or null for types endercore does not know.
     */
    @Nullable
    public static SkullModelBase createSkullModel(EntityModelSet modelSet, SkullBlock.Type type) {
        SkullModelFactory factory = SKULL_MODELS.get(type);
        return factory != null ? factory.factory().apply(modelSet.bakeLayer(factory.location())) : null;
    }
}
