package com.enderio.enderio.datagen.common.loot;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.init.EIOChestLoot;
import com.enderio.enderio.platform.neoforge.NeoForgeBrokenSpawnerLootModifier;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.predicates.AnyOfCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import java.util.Optional;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.AddTableLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.concurrent.CompletableFuture;

public class EIOLootModifiersProvider extends GlobalLootModifierProvider {

    public EIOLootModifiersProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, EnderIO.MOD_ID);
    }

    @Override
    protected void start() {
        // TODO: NEO-PORT: neoforge:global_loot_modifiers file gets overwritten when
        // armory is enabled.

        add("broken_spawner", new NeoForgeBrokenSpawnerLootModifier(
            Optional.of(Holder.direct(MatchBlock.blockMatches(BuiltInRegistries.BLOCK, Blocks.SPAWNER).build())),
            IGlobalLootModifier.DEFAULT_PRIORITY));

        // The injected tables and their targets are shared with the Fabric loot hook (EIOChestLoot).
        for (EIOChestLoot.Injection injection : EIOChestLoot.ALL) {
            modifyChestLoot(injection);
        }
    }

    private void modifyChestLoot(EIOChestLoot.Injection injection) {
        var mappedTargetConditions = injection.targetIds().stream().map(LootTableIdCondition::builder)
                .toArray(LootTableIdCondition.Builder[]::new);
        add(injection.name(),
                new AddTableLootModifier(
                        Optional.of(Holder.direct(AnyOfCondition.anyOf(mappedTargetConditions).build())),
                        IGlobalLootModifier.DEFAULT_PRIORITY,
                        injection.table()));
    }
}
