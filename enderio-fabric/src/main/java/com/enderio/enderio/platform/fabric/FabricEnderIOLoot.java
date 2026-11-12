package com.enderio.enderio.platform.fabric;

import com.enderio.enderio.content.broken_spawner.BrokenSpawnerLoot;
import com.enderio.enderio.init.EIOChestLoot;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loot on Fabric. NeoForge uses global loot modifiers ({@code data/neoforge/loot_modifiers}, left out of the Fabric
 * jar, isolation rule 3). Both are applied to the generated drops ({@code LootTableEvents.MODIFY_DROPS}), as the
 * modifiers are:
 * <ul>
 *     <li>{@code neoforge:add_table} for each {@link EIOChestLoot.Injection}: when one of its target tables is rolled,
 *     {@code enderio:chests/<name>} is rolled with the same context and its items are added (whatever the target
 *     table's source, like the modifier's {@code neoforge:loot_table_id} condition).</li>
 *     <li>{@code enderio:broken_spawner}: {@link BrokenSpawnerLoot#addDrops} on the drops of
 *     {@code minecraft:blocks/spawner}.</li>
 * </ul>
 */
public final class FabricEnderIOLoot {
    public static final ResourceKey<LootTable> SPAWNER = ResourceKey.create(Registries.LOOT_TABLE,
        Identifier.withDefaultNamespace("blocks/spawner"));

    private static final Map<ResourceKey<LootTable>, List<EIOChestLoot.Injection>> INJECTIONS = new HashMap<>();

    private FabricEnderIOLoot() {
    }

    static void register() {
        for (EIOChestLoot.Injection injection : EIOChestLoot.ALL) {
            for (Identifier target : injection.targetIds()) {
                INJECTIONS.computeIfAbsent(ResourceKey.create(Registries.LOOT_TABLE, target), key -> new ArrayList<>())
                    .add(injection);
            }
        }

        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> table.unwrapKey().ifPresent(key -> {
            if (key.equals(SPAWNER)) {
                BrokenSpawnerLoot.addDrops(drops, context);
            }

            addInjectedLoot(key, context, drops);
        }));
    }

    /** The chest loot Ender IO adds to {@code target} (also used by the game tests). */
    public static List<EIOChestLoot.Injection> injectionsFor(ResourceKey<LootTable> target) {
        return INJECTIONS.getOrDefault(target, List.of());
    }

    private static void addInjectedLoot(ResourceKey<LootTable> key, LootContext context, List<ItemStack> drops) {
        for (EIOChestLoot.Injection injection : injectionsFor(key)) {
            LootTable injected = context.getLevel().getServer().reloadableRegistries().getLootTable(injection.table());
            injected.getRandomItemsRaw(context, drops::add);
        }
    }
}
