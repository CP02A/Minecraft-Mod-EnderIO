package com.enderio.enderio.platform.fabric.client;

import com.enderio.enderio.client.EnderIOClient;
import net.fabricmc.api.ClientModInitializer;

/**
 * enderio's Fabric client entry point (NeoForge: {@code platform.neoforge.client.NeoForgeEnderIOClient}). Fabric
 * Loader runs it on the physical client after every mod's {@code main} entry point, so Ender IO's content is
 * registered already. The shared client setup ({@link EnderIOClient#init}: screens, renderers, models, client hooks)
 * registers through endercore's {@code ClientServices}; this adds the Fabric counterparts of the NeoForge-only client
 * glue ({@link FabricEnderIOClientEvents}, the client mixins in {@code platform.fabric.client.mixin}).
 * <p>
 * Client payload handlers need nothing here: {@code EIONetwork} registers them with endercore's
 * {@code PayloadRegistrations}, whose Fabric client side binds them to {@code ClientPlayNetworking}.
 */
public final class EnderIOFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EnderIOClient.init();
        FabricEnderIOClientEvents.register();
    }
}
