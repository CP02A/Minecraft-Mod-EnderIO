package com.enderio.core.fabric.clientgametest;

import com.enderio.core.client.fluid.FluidModelRegistration;
import com.enderio.core.fabric.gametest.EnderCoreGameTestMod;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.client.HudLayer;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.resources.Identifier;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client registrations for the test content, made through the shared endercore client code, i.e. through
 * {@code ClientServices.CLIENT} (the Fabric implementation under test).
 */
public final class EnderCoreClientGameTestMod implements ClientModInitializer {
    /** The HUD test layer: a solid square in this colour at {@link #HUD_SQUARE_X}/{@link #HUD_SQUARE_Y}. */
    public static final int HUD_SQUARE_COLOR = 0xFF00FF00;
    public static final int HUD_SQUARE_X = 8;
    public static final int HUD_SQUARE_Y = 8;
    public static final int HUD_SQUARE_SIZE = 24;
    /** How often the HUD layer was drawn. */
    public static final AtomicInteger HUD_LAYER_CALLS = new AtomicInteger();

    @Override
    public void onInitializeClient() {
        // Fluid model (textures + tint) of TEST_FLUID: ClientServices.CLIENT.registerFluidModel -> FluidRenderingRegistry.
        FluidModelRegistration.register(EnderCoreGameTestMod.FLUIDS);

        // Level-aware block state model reading model data (FabricLevelAwareBlockStateModel, FabricModelData).
        ClientServices.CLIENT.registerBlockStateModelType(ModelDataTestModel.ID, ModelDataTestModel.Unbaked.MAP_CODEC);

        // HUD layer above the crosshair (HudElementRegistry).
        HudLayer layer = (graphics, deltaTracker) -> {
            HUD_LAYER_CALLS.incrementAndGet();
            graphics.fill(HUD_SQUARE_X, HUD_SQUARE_Y, HUD_SQUARE_X + HUD_SQUARE_SIZE, HUD_SQUARE_Y + HUD_SQUARE_SIZE,
                HUD_SQUARE_COLOR);
        };
        ClientServices.CLIENT.registerHudLayer(HudLayer.Vanilla.CROSSHAIR,
            Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "test_square"), layer);
    }
}
