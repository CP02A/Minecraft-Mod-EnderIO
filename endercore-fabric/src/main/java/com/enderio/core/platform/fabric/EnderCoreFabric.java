package com.enderio.core.platform.fabric;

import com.enderio.core.EnderCore;
import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.recipes.RecipeLookup;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * endercore's Fabric entry point ({@code main}). Shared construction work is in {@link EnderCore#init()}; the rest
 * wires the shared hooks to Fabric API events.
 */
public final class EnderCoreFabric implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<RecipeSerializer<?>> SYNCED_SERIALIZERS = Collections.synchronizedSet(new HashSet<>());
    private static boolean afterMain;

    @Override
    public void onInitialize() {
        FabricPlatformInfo.init();
        NetworkVersionCheck.init();
        FabricPlatformDataMaps.init();
        EnderCore.init();

        // EnderBlockEntity hooks (NeoForge: IBlockEntityExtension#onLoad / #onChunkUnloaded).
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                enderBlockEntity.onLoad();
            }
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> chunk.getBlockEntities().values().forEach(blockEntity -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                enderBlockEntity.onChunkUnloaded();
            }
        }));

        // RecipeLookup.syncToClients works per recipe type; Fabric syncs per serializer. Before each datapack sync,
        // mark the serializers of every recipe of a synced type (the server's recipes are known by then).
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> syncRecipeSerializers(player.level().getServer()));

        if (FabricLoader.getInstance().isDevelopmentEnvironment() && Boolean.getBoolean("endercore.fabric.stopAfterStart")) {
            // Dev launch smoke test (runServer -PendercoreStopAfterStart): stop once the server is up.
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                LOGGER.info("endercore: server started, stopping (endercore.fabric.stopAfterStart)");
                server.halt(false);
            });
        }
    }

    /**
     * Called from the {@code client}/{@code server} entry points, which Fabric Loader runs after every mod's
     * {@code main} entry point: the closest Fabric equivalent of NeoForge's common setup.
     */
    public static synchronized void afterAllMainEntryPoints() {
        if (afterMain) {
            return;
        }

        afterMain = true;
        FabricPlatformEvents.runCommonSetup();
        FabricRegistration.reportPending();
    }

    private static void syncRecipeSerializers(MinecraftServer server) {
        Set<RecipeType<?>> types = RecipeLookup.clientSyncedTypes();
        if (types.isEmpty()) {
            return;
        }

        for (var holder : server.getRecipeManager().recipeMap().values()) {
            if (types.contains(holder.value().getType())) {
                RecipeSerializer<?> serializer = holder.value().getSerializer();
                if (SYNCED_SERIALIZERS.add(serializer)) {
                    RecipeSynchronization.synchronizeRecipeSerializer(serializer);
                }
            }
        }
    }
}
