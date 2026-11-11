package com.enderio.enderio.gametests.content;

import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.content.travel.travel_anchor.TravelAnchorBlockEntity;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

@ForEachTest(groups = "content.travel")
public class TravelAnchorTests {

    private static final BlockPos ANCHOR = new BlockPos(0, 1, 0);

    @GameTest
    @TestHolder(description = "A travel anchor registers a named travel target and removes it again when broken.")
    public static void travelAnchorRegistersTarget(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1)
            .set(0, 0, 0, EIOBlocks.TRAVEL_ANCHOR.get().defaultBlockState()));

        test.onGameTest(EnderGameTestHelper.class, helper -> helper.startSequence()
            .thenExecute(() -> {
                var anchor = helper.getBlockEntity(ANCHOR, TravelAnchorBlockEntity.class);
                anchor.setName("gametest_anchor");
                anchor.setIsVisible(true);
            })
            .thenExecuteAfter(1, () -> {
                var target = TravelTargetSavedData.getTravelData(helper.getLevel()).getTravelTarget(helper.absolutePos(ANCHOR));
                helper.assertTrue(target.isPresent(), "travel target registered for the anchor");

                var anchor = helper.getBlockEntity(ANCHOR, TravelAnchorBlockEntity.class);
                helper.assertValueEqual(anchor.getName(), "gametest_anchor", "anchor name");
                helper.assertTrue(anchor.isVisible(), "anchor is visible");
            })
            .thenExecute(() -> helper.destroyBlock(ANCHOR))
            .thenExecuteAfter(1, () -> {
                var target = TravelTargetSavedData.getTravelData(helper.getLevel()).getTravelTarget(helper.absolutePos(ANCHOR));
                helper.assertFalse(target.isPresent(), "travel target removed with the anchor");
            })
            .thenSucceed());
    }
}
