package com.enderio.enderio.datagen.common.advancement;

import com.enderio.enderio.content.advancements.AdvancementsLang;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlock;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.ItemUsedOnLocationTrigger;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Comparator;

public class MachinesAdvancementGenerator extends AdvancementSubProvider {
    public MachinesAdvancementGenerator(BootstrapContext<Advancement> output) {
        super(output);
    }

    @Override
    public void generate() {
        HolderGetter<Block> blocks = output.lookup(Registries.BLOCK);

        Advancement.Builder builder = Advancement.Builder
            .advancement()
            .parent(Identifier.withDefaultNamespace("adventure/root"))
            .display(EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).asItem(), AdvancementsLang.PLACE_CAPACITOR_BANK_ADVANCEMENT_TITLE,
                AdvancementsLang.PLACE_CAPACITOR_BANK_ADVANCEMENT_DESCRIPTION, AdvancementType.TASK, true, true, false)
            .addCriterion("place_capacitor_bank", placedBlock(blocks, EIOBlocks.CAPACITOR_BANKS.values().stream().map(DeferredHolder::get)
                .sorted(Comparator.comparing(BuiltInRegistries.BLOCK::getKey)).toArray(CapacitorBankBlock[]::new)));

        builder.save(output, CapacitorBankBlock.PLACE_ADVANCEMENT_ID.toString());
    }

    public static Criterion<ItemUsedOnLocationTrigger.TriggerInstance> placedBlock(HolderGetter<Block> lookup, Block... blocks) {
        return ItemUsedOnLocationTrigger.TriggerInstance.placedBlock(placedBlockCondition(lookup, blocks));
    }

    public static LootItemCondition.Builder placedBlockCondition(HolderGetter<Block> lookup, Block... blocks) {
        if (blocks.length == 0) {
            throw new IllegalArgumentException("No valid blocks");
        }

        LootItemCondition.Builder mainBuilder = null;
        for (Block block : blocks) {
            var builder = MatchBlock.blockMatches(lookup, block);
            mainBuilder = mainBuilder == null ? builder : mainBuilder.or(builder);
        }
        return mainBuilder;
    }
}
