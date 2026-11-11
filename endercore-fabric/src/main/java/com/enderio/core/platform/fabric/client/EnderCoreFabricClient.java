package com.enderio.core.platform.fabric.client;

import com.enderio.core.common.blockentity.EnderBlockEntity;
import com.enderio.core.common.recipes.RecipeLookup;
import com.enderio.core.platform.fabric.EnderCoreFabric;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.minecraft.world.item.crafting.RecipeMap;

/**
 * endercore's Fabric client entry point. Fabric Loader runs it after every mod's {@code main} entry point, so this
 * is where the shared common setup tasks run on the physical client.
 */
public final class EnderCoreFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EnderCoreFabric.afterAllMainEntryPoints();
        FabricClientNetworking.init();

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
    }
}
