package com.enderio.enderio.gametests.content;

import com.enderio.enderio.content.glass.FusedQuartzBlock;
import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.content.glass.GlassCollisionPredicate;
import com.enderio.enderio.content.glass.GlassLighting;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

@ForEachTest(groups = "content.glass")
public class GlassTests {

    @GameTest
    @TestHolder(description = "Every fused quartz / clear glass variant can be placed from its item and keeps its properties.")
    public static void glassVariantsPlaceAndBehave(final DynamicTest test) {
        // One column per glass identifier, plain + one dyed variant.
        int variants = EIOBlocks.GLASS_BLOCKS.size();
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(variants, 2, 2));

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = helper.makeMockPlayer(GameType.CREATIVE);
            int x = 0;
            for (GlassBlocks glass : EIOBlocks.GLASS_BLOCKS.values()) {
                var plainPos = new BlockPos(x, 1, 0);
                var dyedPos = new BlockPos(x, 1, 1);
                // Place against the floor like a player would.
                helper.placeAt(player, new ItemStack(glass.CLEAR.get()), plainPos.below(), Direction.UP);
                helper.placeAt(player, new ItemStack(glass.COLORS.get(DyeColor.LIGHT_BLUE).get()), dyedPos.below(), Direction.UP);

                helper.assertBlockPresent(glass.CLEAR.get(), plainPos);
                helper.assertBlockPresent(glass.COLORS.get(DyeColor.LIGHT_BLUE).get(), dyedPos);

                var absolute = helper.absolutePos(plainPos);
                var state = helper.getLevel().getBlockState(absolute);
                var block = (FusedQuartzBlock) state.getBlock();
                var id = glass.getGlassIdentifier();

                int expectedLight = id.lighting() == GlassLighting.EMITTING ? 15 : 0;
                helper.assertValueEqual(state.getLightEmission(helper.getLevel(), absolute), expectedLight,
                    "light emission of " + block);

                if (id.explosionResistance()) {
                    helper.assertTrue(block.getExplosionResistance() > Blocks.GLASS.getExplosionResistance(),
                        block + " should be blast resistant");
                }

                boolean playersPass = id.collisionPredicate() == GlassCollisionPredicate.PLAYERS_PASS;
                boolean emptyForPlayer = state.getCollisionShape(helper.getLevel(), absolute, CollisionContext.of(player)).isEmpty();
                helper.assertValueEqual(emptyForPlayer, playersPass, "player collision passes through " + block);
                x++;
            }

            helper.succeed();
        });
    }
}
