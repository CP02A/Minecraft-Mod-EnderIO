package com.enderio.enderio.datagen;

import com.enderio.enderio.api.EnderIOAPI;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.datagen.client.EnderIOClientDataGen;
import com.enderio.enderio.datagen.common.advancement.EIOAdvancementGenerator;
import com.enderio.enderio.datagen.common.advancement.MachinesAdvancementGenerator;
import com.enderio.enderio.datagen.common.data_maps.GrindingBallDataMapProvider;
import com.enderio.enderio.datagen.common.data_maps.RangeExtenderDataMapProvider;
import com.enderio.enderio.datagen.common.data_maps.ReagentDataMapProvider;
import com.enderio.enderio.datagen.common.datapack_registries.ConduitsBootstrap;
import com.enderio.enderio.datagen.common.loot.ChestLootProvider;
import com.enderio.enderio.datagen.common.loot.EIOBlockLootProvider;
import com.enderio.enderio.datagen.common.loot.EIOLootModifiersProvider;
import com.enderio.enderio.datagen.common.recipes.EnderIORecipeProvider;
import com.enderio.enderio.datagen.common.souldata.SoulDataProvider;
import com.enderio.enderio.datagen.common.tags.EIOBlockTagsProvider;
import com.enderio.enderio.datagen.common.tags.EIOEntityTagsProvider;
import com.enderio.enderio.datagen.common.tags.EIOFluidTagsProvider;
import com.enderio.enderio.datagen.common.tags.EIOItemTagsProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;

/**
 * Data generation entrypoint.
 * <p>
 * 26.x splits data generation in three:
 * <ul>
 *     <li>{@link GatherDataRegistryEntriesEvent}: datapack registry entries. Recipes, advancements and loot tables are
 *     registry entries now, so their providers are registry bootstraps rather than {@code DataProvider}s.</li>
 *     <li>Server data (tags, data maps, loot modifiers, ...).</li>
 *     <li>{@link GatherDataEvent.Client}: client assets (models, client items, language, sounds).</li>
 * </ul>
 * Only the {@code clientData} run is used: it adds the server providers as well, because separate client and server
 * runs into one output folder delete each other's files.
 */
@Mod(EnderIOAPI.MOD_ID)
public class EnderIODataGen {

    public EnderIODataGen(IEventBus eventBus) {
        eventBus.addListener(this::gatherRegistryEntries);
        eventBus.addListener(GatherDataEvent.Server.class, this::gatherServerData);
        eventBus.addListener(GatherDataEvent.Client.class, this::gatherServerData);
        // Lambda keeps client-only classes unlinked on the server data run.
        eventBus.addListener(GatherDataEvent.Client.class, event -> EnderIOClientDataGen.gather(event));
    }

    private void gatherRegistryEntries(GatherDataRegistryEntriesEvent event) {
        event.add(EnderIORegistries.Keys.CONDUIT, ConduitsBootstrap::bootstrap)
            .recipe(EnderIORecipeProvider::new)
            .advancement(EIOAdvancementGenerator::new, MachinesAdvancementGenerator::new)
            .lootTable(new LootTableProvider.SubProviderEntry(EIOBlockLootProvider::new, LootContextParamSets.BLOCK),
                new LootTableProvider.SubProviderEntry(ChestLootProvider::new, LootContextParamSets.CHEST));
    }

    private void gatherServerData(GatherDataEvent event) {
        event.createBlockAndItemTags(EIOBlockTagsProvider::new, EIOItemTagsProvider::new);
        event.createProvider(EIOFluidTagsProvider::new);
        event.createProvider(EIOEntityTagsProvider::new);

        event.createProvider(GrindingBallDataMapProvider::new);
        event.createProvider(ReagentDataMapProvider::new);
        event.createProvider(RangeExtenderDataMapProvider::new);

        event.createProvider(SoulDataProvider::new);
        event.createProvider(EIOLootModifiersProvider::new);
    }
}
