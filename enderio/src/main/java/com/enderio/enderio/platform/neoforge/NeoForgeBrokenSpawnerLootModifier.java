package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.content.broken_spawner.BrokenSpawnerLoot;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.Optional;

/**
 * The {@code enderio:broken_spawner} global loot modifier; the drop logic is shared ({@link BrokenSpawnerLoot}).
 */
public class NeoForgeBrokenSpawnerLootModifier extends LootModifier {
    public static final MapCodec<NeoForgeBrokenSpawnerLootModifier> CODEC = RecordCodecBuilder
        .mapCodec(inst -> codecStart(inst).apply(inst, NeoForgeBrokenSpawnerLootModifier::new));

    public NeoForgeBrokenSpawnerLootModifier(Optional<Holder<LootItemCondition>> conditionsIn, int priority) {
        super(conditionsIn, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        BrokenSpawnerLoot.addDrops(generatedLoot, context);
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
