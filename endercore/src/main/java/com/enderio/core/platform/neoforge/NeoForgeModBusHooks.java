package com.enderio.core.platform.neoforge;

import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import com.enderio.core.EnderCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Runs the registrations the NeoForge platform services queued during mod construction.
 * <p>
 * Subscribed on endercore's mod bus. All mods are constructed before these events fire, so registrations made by
 * Ender IO (which depends on endercore) during its construction are already queued.
 */
@EventBusSubscriber(modid = EnderCore.MOD_ID)
public final class NeoForgeModBusHooks {
    private NeoForgeModBusHooks() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        NeoForgePlatformEvents.COMMON_SETUP.replay(event::enqueueWork);
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        if (event.getRegistryKey().equals(NeoForgeRegistries.Keys.ATTACHMENT_TYPES)) {
            event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, helper -> NeoForgePlatformAttachments.ATTACHMENTS
                .replay(attachment -> helper.register(attachment.id(), NeoForgePlatformAttachments.type(attachment))));
        }

        if (event.getRegistryKey().equals(NeoForgeRegistries.Keys.INGREDIENT_TYPES)) {
            event.register(NeoForgeRegistries.Keys.INGREDIENT_TYPES, helper -> NeoForgePlatformIngredients.TYPES
                .replay(registered -> helper.register(registered.type().id(), registered.nativeType())));
        }
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        NeoForgePlatformTransfer.CAPABILITIES.replay(registration -> registration.accept(event));
    }

    @SubscribeEvent
    public static void onRegisterDataMapTypes(RegisterDataMapTypesEvent event) {
        NeoForgePlatformDataMaps.registerAll(event);
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        NeoForgePlatformNetworking.registerAll(event);
    }
}
