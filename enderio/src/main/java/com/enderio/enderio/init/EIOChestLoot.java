package com.enderio.enderio.init;

import com.enderio.enderio.EnderIO;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

/**
 * Ender IO loot tables that are added to vanilla chest loot tables.
 * <p>
 * NeoForge: datagen writes a {@code neoforge:add_table} global loot modifier per injection
 * ({@code data/enderio/loot_modifiers/<name>.json}). Fabric: a {@code LootTableEvents.MODIFY} listener adds a pool
 * with a nested-table entry for {@link Injection#table()} to each of {@link Injection#targets()}; it reads nothing
 * from the NeoForge files.
 */
public final class EIOChestLoot {
    // TODO: Rarer loot, like nether and ancient city.
    // Can wait until a further balance pass, maybe once we have tools and armor in.
    public static final Injection COMMON_LOOT = new Injection("common_loot", List.of("chests/abandoned_mineshaft",
//            "chests/ancient_city",
//            "chests/ancient_city_ice_box",
//            "chests/bastion_bridge",
//            "chests/bastion_hoglin_stable",
//            "chests/bastion_other",
//            "chests/bastion_treasure",
        "chests/buried_treasure", "chests/desert_pyramid", "chests/end_city_treasure", "chests/igloo_chest",
        "chests/jungle_temple", "chests/jungle_temple_dispenser",
//            "chests/nether_bridge",
        "chests/pillager_outpost", "chests/ruined_portal", "chests/shipwreck_map", "chests/shipwreck_supply",
        "chests/shipwreck_treasure", "chests/simple_dungeon", "chests/stronghold_corridor",
        "chests/stronghold_crossing", "chests/stronghold_library", "chests/underwater_ruin_big",
        "chests/underwater_ruin_small", "chests/woodland_mansion"));

    public static final Injection ALLOY_LOOT = new Injection("alloy_loot", List.of("chests/village/village_armorer",
        "chests/village/village_toolsmith", "chests/village/village_weaponsmith"));

    public static final List<Injection> ALL = List.of(COMMON_LOOT, ALLOY_LOOT);

    private EIOChestLoot() {
    }

    /**
     * @param name    the injection name; the added table is {@code enderio:chests/<name>}.
     * @param targets the vanilla loot tables (ids parsed with the {@code minecraft} default namespace).
     */
    public record Injection(String name, List<String> targets) {
        public ResourceKey<LootTable> table() {
            return ResourceKey.create(Registries.LOOT_TABLE, EnderIO.rl("chests/" + name));
        }

        public List<Identifier> targetIds() {
            return targets.stream().map(Identifier::parse).toList();
        }
    }
}
