package com.enderio.core.platform.neoforge.client;

import com.enderio.core.EnderCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

/**
 * Replays the client registrations queued by {@link NeoForgePlatformClient}. Subscribed on endercore's mod bus,
 * physical client only.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeClientModBusHooks {
    private NeoForgeClientModBusHooks() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        NeoForgePlatformClient.CLIENT_SETUP.replay(event::enqueueWork);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        NeoForgePlatformClient.RENDERERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        NeoForgePlatformClient.KEY_MAPPINGS.replay(event::register);
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        NeoForgePlatformClient.MENU_SCREENS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterBlockStateModels(RegisterBlockStateModels event) {
        NeoForgePlatformClient.BLOCK_STATE_MODELS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterItemModels(RegisterItemModelsEvent event) {
        NeoForgePlatformClient.ITEM_MODELS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterSpecialModels(RegisterSpecialModelRendererEvent event) {
        NeoForgePlatformClient.SPECIAL_MODELS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        NeoForgePlatformClient.FLUID_MODELS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event) {
        NeoForgePlatformClient.ITEM_DECORATORS.replay(registration -> registration.accept(event));
    }
}
