package com.enderio.enderio.gametests.content;

import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.paint.block.PaintedBlock;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.util.List;
import java.util.function.Supplier;

@ForEachTest(groups = "content.paint")
public class PaintedBlockTests {

    private static final List<Supplier<? extends Block>> PAINTED_BLOCKS = List.of(
        EIOBlocks.PAINTED_FENCE,
        EIOBlocks.PAINTED_FENCE_GATE,
        EIOBlocks.PAINTED_STAIRS,
        EIOBlocks.PAINTED_TRAPDOOR,
        EIOBlocks.PAINTED_CRAFTING_TABLE,
        EIOBlocks.PAINTED_WALL,
        EIOBlocks.PAINTED_GLOWSTONE,
        EIOBlocks.PAINTED_REDSTONE_BLOCK);

    @GameTest
    @TestHolder(description = "Painted blocks placed from a painted item keep their paint and drop it again.")
    public static void paintedBlocksKeepPaint(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(PAINTED_BLOCKS.size(), 2, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = helper.makeMockPlayer(GameType.CREATIVE);
            for (int x = 0; x < PAINTED_BLOCKS.size(); x++) {
                Block painted = PAINTED_BLOCKS.get(x).get();
                var stack = new ItemStack(painted);
                stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.OAK_PLANKS));

                var pos = helper.absolutePos(new BlockPos(x, 1, 0));
                if (!(stack.getItem() instanceof BlockItem blockItem)) {
                    throw helper.assertionException(Component.literal(painted + " has no block item"));
                }

                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                blockItem.place(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));

                helper.assertBlockPresent(painted, new BlockPos(x, 1, 0));
                if (!(helper.getLevel().getBlockEntity(pos) instanceof PaintedBlockEntity paintedEntity)) {
                    throw helper.assertionException(Component.literal("No painted block entity for " + painted));
                }

                helper.assertValueEqual(paintedEntity.getPrimaryPaint().orElse(null), Blocks.OAK_PLANKS, "paint of " + painted);

                if (painted instanceof PaintedBlock paintedBlock) {
                    var picked = paintedBlock.getPaintedStack(helper.getLevel(), pos, painted);
                    var paintData = picked.get(EIODataComponents.BLOCK_PAINT);
                    helper.assertValueEqual(paintData == null ? null : paintData.paint(), Blocks.OAK_PLANKS,
                        "paint on the picked item of " + painted);
                }
            }

            helper.succeed();
        });
    }

    @GameTest
    @TestHolder(description = "Painted sand falls as a PaintedSandEntity that carries its paint (synched entity data "
        + "for clients) and lands as painted sand again.")
    public static void paintedSandFallsWithPaint(final DynamicTest test) {
        // The template builder adds a floor below relative y 1, so the sand lands at y 1.
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 5, 1));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var top = new BlockPos(0, 4, 0);
            helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(top, EIOBlocks.PAINTED_SAND.get());
                    if (!(helper.getBlockEntity(top, BlockEntity.class) instanceof PaintedBlockEntity painted)) {
                        throw helper.assertionException(Component.literal("No painted block entity"));
                    }

                    ((com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity) painted)
                        .setPrimaryPaint(Blocks.OAK_PLANKS);
                })
                .thenWaitUntil(() -> {
                    var entities = helper.getEntities(EIOEntities.PAINTED_SAND.get());
                    helper.assertFalse(entities.isEmpty(), "painted sand is falling");
                    var entity = entities.getFirst();
                    helper.assertValueEqual(entity.getPaint(), Blocks.OAK_PLANKS, "paint of the falling entity");
                    var synched = entity.getEntityData().getNonDefaultValues();
                    helper.assertTrue(synched != null && synched.stream()
                            .anyMatch(value -> "minecraft:oak_planks".equals(value.value())),
                        "paint is in the synched entity data: " + synched);
                })
                .thenWaitUntil(() -> helper.assertBlockPresent(EIOBlocks.PAINTED_SAND.get(), new BlockPos(0, 1, 0)))
                .thenExecute(() -> {
                    var landed = helper.getBlockEntity(new BlockPos(0, 1, 0), BlockEntity.class);
                    helper.assertValueEqual(landed instanceof PaintedBlockEntity painted
                        ? painted.getPrimaryPaint().orElse(null) : null, Blocks.OAK_PLANKS, "paint after landing");
                })
                .thenSucceed();
        });
    }
}
