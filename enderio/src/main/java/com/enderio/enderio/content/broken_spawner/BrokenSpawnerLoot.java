package com.enderio.enderio.content.broken_spawner;

import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.config.base.BaseConfig;
import com.enderio.enderio.foundation.tag.EIOTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

/**
 * Adds a broken spawner to the drops of a mined spawner.
 * <p>
 * Loader hooks call {@link #addDrops} for block loot of {@code minecraft:spawner}. NeoForge: the global loot modifier
 * {@code enderio:broken_spawner} ({@code platform.neoforge.NeoForgeBrokenSpawnerLootModifier}, whose condition in
 * {@code data/enderio/loot_modifiers/broken_spawner.json} matches the spawner block). Fabric: a
 * {@code LootTableEvents.MODIFY_DROPS} listener for the {@code minecraft:blocks/spawner} table.
 */
public final class BrokenSpawnerLoot {
    private BrokenSpawnerLoot() {
    }

    public static void addDrops(List<ItemStack> generatedLoot, LootContext context) {
        BlockEntity entity = context.getOptional(LootContextParams.BLOCK_ENTITY);
        if (entity == null) {
            return;
        }
        if (entity instanceof SpawnerBlockEntity spawnerBlockEntity) {
            ItemInstance tool = context.getOptional(LootContextParams.TOOL);
            if (tool != null && !tool.is(EIOTags.Items.BROKEN_SPAWNER_BLACKLIST)) {
                if (context.getRandom().nextFloat() < BaseConfig.COMMON.BLOCKS.BROKEN_SPAWNER_DROP_CHANCE.get()) {
                    BaseSpawner spawner = spawnerBlockEntity.getSpawner();
                    CompoundTag entityTag = spawner.nextSpawnData.getEntityToSpawn();

                    // TODO: should we be copying the entire entity tag?
                    if (entityTag.contains(Entity.TAG_ID)) {
                        Identifier type = Identifier.parse(entityTag.getStringOr(Entity.TAG_ID, ""));
                        ItemStack brokenSpawner = BrokenSpawnerItem.forSoul(Soul.of(type));
                        generatedLoot.add(brokenSpawner);
                    }
                }
            }
        }
    }
}
