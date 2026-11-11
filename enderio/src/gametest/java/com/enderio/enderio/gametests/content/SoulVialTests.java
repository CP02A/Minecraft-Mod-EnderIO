package com.enderio.enderio.gametests.content;

import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

@ForEachTest(groups = "content.soul_vial")
public class SoulVialTests {

    @GameTest
    @TestHolder(description = "An empty soul vial captures a mob and a filled vial releases it again.")
    public static void soulVialCapturesAndReleases(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 3, 3));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL);
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));

            helper.startSequence()
                .thenExecute(() -> {
                    player.setItemInHand(InteractionHand.MAIN_HAND, EIOItems.SOUL_VIAL.get().getDefaultInstance());
                    var result = player.getMainHandItem().interactLivingEntity(player, pig, InteractionHand.MAIN_HAND);
                    helper.assertTrue(result.consumesAction(), "soul vial interaction succeeded: " + result);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertEntityNotPresent(EntityTypes.PIG);
                    var vial = player.getMainHandItem();
                    helper.assertTrue(vial.is(EIOItems.SOUL_VIAL.get()), "player holds the filled vial");
                    var soul = vial.getOrDefault(EIODataComponents.SOUL, Soul.EMPTY);
                    helper.assertTrue(soul.hasEntity(), "vial holds a soul");
                    helper.assertValueEqual(soul.entityType(), EntityTypes.PIG, "captured entity type");
                })
                // Release it on top of the floor block.
                .thenExecute(() -> helper.useOn(new BlockPos(1, 0, 1), player.getMainHandItem(), player, Direction.UP))
                .thenExecuteAfter(1, () -> {
                    helper.assertEntityPresent(EntityTypes.PIG);
                    helper.assertTrue(player.getInventory().contains(EIOItems.SOUL_VIAL.get().getDefaultInstance()),
                        "the empty vial is returned to the player");
                })
                .thenSucceed();
        });
    }
}
