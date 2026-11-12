package com.enderio.core.platform.neoforge.client;

import com.enderio.core.EnderCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Replays the client registrations queued by {@link NeoForgePlatformClient}. Subscribed on endercore's mod bus,
 * physical client only. Events that fire again on resource reload replay every registration each time.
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
        NeoForgePlatformClient.KEY_MAPPING_CATEGORIES.replay(event::registerCategory);
        NeoForgePlatformClient.KEY_MAPPINGS.replay(keyMapping -> event.register(keyMapping.get()));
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

    @SubscribeEvent
    public static void onRegisterStandaloneModels(ModelEvent.RegisterStandalone event) {
        NeoForgePlatformClient.registerStandaloneModels(event);
    }

    @SubscribeEvent
    public static void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        NeoForgePlatformClient.TOOLTIP_COMPONENTS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        NeoForgePlatformClient.BLOCK_TINTS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        NeoForgePlatformClient.RENDER_LAYERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        NeoForgePlatformClient.RENDER_STATE_MODIFIERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        NeoForgePlatformClient.PARTICLE_PROVIDERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterParticleGroups(RegisterParticleGroupsEvent event) {
        NeoForgePlatformClient.PARTICLE_GROUPS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        NeoForgePlatformClient.PIP_RENDERERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        NeoForgePlatformClient.MODEL_LAYERS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onCreateSkullModels(EntityRenderersEvent.CreateSkullModels event) {
        NeoForgePlatformClient.SKULL_MODELS.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        NeoForgePlatformClient.GUI_LAYERS.replay(registration -> registration.accept(event));
    }
}
