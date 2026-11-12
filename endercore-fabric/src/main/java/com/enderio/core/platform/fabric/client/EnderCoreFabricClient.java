package com.enderio.core.platform.fabric.client;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.recipes.RecipeLookup;
import com.enderio.core.platform.fabric.EnderCoreFabric;
import com.enderio.core.platform.fabric.client.model.FabricCompositeModel;
import com.enderio.core.platform.fabric.client.model.FabricFluidContainerItemModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.crafting.RecipeMap;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.List;

/**
 * endercore's Fabric client entry point. Fabric Loader runs it after every mod's {@code main} entry point, so this
 * is where the shared common setup tasks run on the physical client.
 */
public final class EnderCoreFabricClient implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitializeClient() {
        EnderCoreFabric.afterAllMainEntryPoints();
        FabricClientNetworking.init();
        FabricClientDataMaps.init();

        // NeoForge's model loaders used by shared assets, under endercore ids (the Fabric builds rewrite the asset
        // keys): neoforge:composite block models, neoforge:fluid_container item models.
        FabricCompositeModel.register();
        ItemModels.ID_MAPPER.put(FabricFluidContainerItemModel.TYPE, FabricFluidContainerItemModel.Unbaked.MAP_CODEC);

        // EnderBlockEntity hooks (NeoForge: IBlockEntityExtension); update tags and packets: client mixins.
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                enderBlockEntity.onLoad();
            }
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> chunk.getBlockEntities().values().forEach(blockEntity -> {
            if (blockEntity instanceof EnderBlockEntity enderBlockEntity) {
                enderBlockEntity.onChunkUnloaded();
            }
        }));

        // Recipes the server synced (RecipeLookup.syncToClients), see EnderCoreFabric#syncRecipeSerializers.
        ClientRecipeSynchronizedEvent.EVENT.register((client, recipes) ->
            RecipeLookup.setClientRecipes(SyncedRecipeLookup.recipeMap(recipes.recipes())));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> RecipeLookup.setClientRecipes(RecipeMap.EMPTY));

        // NeoForge runs client setup after common setup, before the game is ready; Fabric's closest point after every
        // client entry point is the client start.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> FabricPlatformClient.runClientSetup());

        if (FabricLoader.getInstance().isDevelopmentEnvironment() && Boolean.getBoolean("endercore.fabric.stopAfterStart")) {
            // Dev launch smoke test (runClient -PendercoreStopAfterStart): load the client mixin targets so their
            // injection points are checked (defaultRequire = 1), then quit once the client is up.
            ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
                for (String target : List.of("net.minecraft.client.multiplayer.ClientPacketListener",
                    "net.minecraft.world.level.chunk.LevelChunk", "net.minecraft.world.item.crafting.RecipeManager",
                    "net.minecraft.world.entity.player.Player", "net.minecraft.client.gui.Gui",
                    "net.minecraft.client.MouseHandler", "net.minecraft.client.player.LocalPlayer",
                    "net.minecraft.client.renderer.entity.player.AvatarRenderer",
                    "net.minecraft.client.renderer.blockentity.SkullBlockRenderer",
                    "net.minecraft.client.gui.screens.inventory.AbstractContainerScreen",
                    "net.minecraft.client.resources.model.BlockStateModelLoader")) {
                    try {
                        Class.forName(target, false, EnderCoreFabricClient.class.getClassLoader());
                    } catch (ClassNotFoundException e) {
                        throw new IllegalStateException(e);
                    }
                }

                LOGGER.info("endercore: client started, mixin targets loaded, stopping (endercore.fabric.stopAfterStart)");
                client.stop();
            });
        }
    }
}
