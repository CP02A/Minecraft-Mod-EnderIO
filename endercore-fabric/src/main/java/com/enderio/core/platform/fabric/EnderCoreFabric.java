package com.enderio.core.platform.fabric;

import com.enderio.core.EnderCore;
import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.recipes.RecipeLookup;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * endercore's Fabric entry point ({@code main}). Shared construction work is in {@link EnderCore#init()}; the rest
 * wires the shared hooks to Fabric API events.
 */
public final class EnderCoreFabric implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<RecipeSerializer<?>> SYNCED_SERIALIZERS = Collections.synchronizedSet(new HashSet<>());
    private static boolean afterMain;
    /** Block entities waiting for {@code onLoad} (server thread only). */
    private static final Map<ServerLevel, List<EnderBlockEntity>> FRESH_BLOCK_ENTITIES = new HashMap<>();

    @Override
    public void onInitialize() {
        FabricPlatformInfo.init();
        NetworkVersionCheck.init();
        FabricPlatformDataMaps.init();
        EnderCore.init();
        FabricLookupInvalidation.init();

        // EnderBlockEntity hooks (NeoForge: IBlockEntityExtension#onLoad / #onChunkUnloaded). NeoForge calls onLoad at
        // the start of the level's next block entity tick (Level#addFreshBlockEntities), not while the chunk loads:
        // onLoad may read neighbouring blocks (redstone), and doing that inside a chunk load loads the next chunk from
        // within it, which hangs the server. The same deferral here.
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                FRESH_BLOCK_ENTITIES.computeIfAbsent(level, l -> new ArrayList<>()).add(enderBlockEntity);
            }
        });
        ServerTickEvents.START_LEVEL_TICK.register(level -> {
            List<EnderBlockEntity> fresh = FRESH_BLOCK_ENTITIES.remove(level);
            if (fresh != null) {
                for (EnderBlockEntity blockEntity : fresh) {
                    if (!blockEntity.isRemoved() && blockEntity.hasLevel()) {
                        blockEntity.onLoad();
                    }
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FRESH_BLOCK_ENTITIES.clear());
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> chunk.getBlockEntities().values().forEach(blockEntity -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                enderBlockEntity.onChunkUnloaded();
            }
        }));

        // RecipeLookup.syncToClients works per recipe type; Fabric syncs per serializer. Serializers named with
        // RecipeLookup.syncSerializersToClients are registered at startup (afterAllMainEntryPoints). As a fallback,
        // before each datapack sync, also mark the serializers of every recipe of a synced type; those only reach
        // clients that already know them, and only from the next recipe reload on.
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

        // Fabric syncs recipes per serializer: the client lists its synced serializers when it joins a server, and the
        // server's recipe map indexes them when it is built. Both happen before the first datapack sync, so the
        // serializers named during common setup are registered now (syncRecipeSerializers only adds late ones).
        RecipeLookup.clientSyncedSerializers().forEach(EnderCoreFabric::synchronizeRecipeSerializer);
    }

    private static void synchronizeRecipeSerializer(RecipeSerializer<?> serializer) {
        if (SYNCED_SERIALIZERS.add(serializer)) {
            RecipeSynchronization.synchronizeRecipeSerializer(serializer);
        }
    }

    private static void syncRecipeSerializers(MinecraftServer server) {
        Set<RecipeType<?>> types = RecipeLookup.clientSyncedTypes();
        if (types.isEmpty()) {
            return;
        }

        for (var holder : server.getRecipeManager().recipeMap().values()) {
            if (types.contains(holder.value().getType())) {
                synchronizeRecipeSerializer(holder.value().getSerializer());
            }
        }
    }
}
