package com.enderio.enderio.fabric.gametest;

import com.enderio.core.platform.Services;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOChestLoot;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.platform.fabric.FabricEnderIOLoot;
import com.enderio.enderio.platform.fabric.FabricExtensions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The enderio Fabric glue that has no NeoForge counterpart test: painted block friction and sound (mixins), chest loot
 * injection, and the teleport hook.
 */
public class FabricGlueGameTests {

    @GameTest
    public void paintedBlockUsesPaintFrictionAndSound(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        Block painted = EIOBlocks.PAINTED_STAIRS.get();
        ItemStack stack = new ItemStack(painted);
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.PACKED_ICE));

        BlockPos pos = helper.absolutePos(new BlockPos(1, 0, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
            stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));

        if (!(helper.getLevel().getBlockEntity(pos) instanceof PaintedBlockEntity paintedEntity)) {
            throw helper.assertionException("No painted block entity");
        }

        helper.assertValueEqual(paintedEntity.getPrimaryPaint().orElse(null), Blocks.PACKED_ICE, "paint");
        var state = helper.getLevel().getBlockState(pos);
        helper.assertValueEqual(FabricExtensions.getFriction(state, helper.getLevel(), pos, null),
            Blocks.PACKED_ICE.getFriction(), "friction of a packed-ice painted block");
        helper.assertValueEqual(FabricExtensions.getSoundType(state, helper.getLevel(), pos, null), SoundType.GLASS,
            "sound of a packed-ice painted block");
        helper.succeed();
    }

    @GameTest
    public void chestLootIsInjected(GameTestHelper helper) {
        ResourceKey<LootTable> mineshaft = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.withDefaultNamespace("chests/abandoned_mineshaft"));
        helper.assertValueEqual(FabricEnderIOLoot.injectionsFor(mineshaft), java.util.List.of(EIOChestLoot.COMMON_LOOT),
            "injections for chests/abandoned_mineshaft");

        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(EIOChestLoot.COMMON_LOOT.table());
        helper.assertTrue(table != LootTable.EMPTY, "enderio:chests/common_loot is loaded");
        helper.succeed();
    }

    @GameTest
    public void teleportHookPassesTargetWithoutObelisk(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 target = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3)));
        helper.assertValueEqual(Services.EVENTS.fireEntityTeleport(player, helper.getLevel(), target), target,
            "teleport target without an inhibitor obelisk");
        helper.succeed();
    }
}
