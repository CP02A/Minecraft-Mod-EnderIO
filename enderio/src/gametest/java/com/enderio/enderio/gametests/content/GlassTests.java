package com.enderio.enderio.gametests.content;

import com.enderio.enderio.content.glass.FusedQuartzBlock;
import com.enderio.enderio.platform.EnderIOServices;
import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.content.glass.GlassCollisionPredicate;
import com.enderio.enderio.content.glass.GlassLighting;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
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
        // Bottom layer: a stone floor to place the glass on.
        test.registerGameTestTemplate(() -> {
            var builder = StructureTemplateBuilder.withSize(variants, 2, 2);
            for (int fx = 0; fx < variants; fx++) {
                builder.set(fx, 0, 0, Blocks.STONE.defaultBlockState());
                builder.set(fx, 0, 1, Blocks.STONE.defaultBlockState());
            }
            return builder;
        });

        test.onGameTest(EnderGameTestHelper.class, helper -> {
            var player = helper.makeMockPlayer(GameType.CREATIVE);
            int x = 0;
            for (GlassBlocks glass : EIOBlocks.GLASS_BLOCKS.values()) {
                var plainPos = new BlockPos(x, 2, 0);
                var dyedPos = new BlockPos(x, 2, 1);
                // Place against the floor like a player would.
                // NeoForge's placement hook uses the stack in the player's hand, so hold it there.
                var plainStack = new ItemStack(glass.CLEAR.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, plainStack);
                helper.placeAt(player, plainStack, plainPos.below(), Direction.UP);
                var dyedStack = new ItemStack(glass.COLORS.get(DyeColor.LIGHT_BLUE).get());
                player.setItemInHand(InteractionHand.MAIN_HAND, dyedStack);
                helper.placeAt(player, dyedStack, dyedPos.below(), Direction.UP);

                helper.assertBlockPresent(glass.CLEAR.get(), plainPos);
                helper.assertBlockPresent(glass.COLORS.get(DyeColor.LIGHT_BLUE).get(), dyedPos);

                var absolute = helper.absolutePos(plainPos);
                var state = helper.getLevel().getBlockState(absolute);
                var block = (FusedQuartzBlock) state.getBlock();
                var id = glass.getGlassIdentifier();

                int expectedLight = id.lighting() == GlassLighting.EMITTING ? 15 : 0;
                helper.assertValueEqual(EnderIOServices.EXTENSIONS.getLightEmission(state, helper.getLevel(), absolute), expectedLight,
                    "light emission of " + block);

                if (id.explosionResistance()) {
                    helper.assertTrue(block.getExplosionResistance() > Blocks.GLASS.getExplosionResistance(),
                        block + " should be blast resistant");
                }

                // "Block <non-players>" variants let players through as well.
                boolean playersPass = switch (id.collisionPredicate()) {
                    case PLAYERS_PASS, MONSTER_BLOCK, ANIMALS_BLOCK -> true;
                    case NONE, PLAYERS_BLOCK, MONSTER_PASS, ANIMALS_PASS -> false;
                };
                boolean emptyForPlayer = state.getCollisionShape(helper.getLevel(), absolute, CollisionContext.of(player)).isEmpty();
                helper.assertValueEqual(emptyForPlayer, playersPass, "player collision passes through " + block);
                x++;
            }

            helper.succeed();
        });
    }
}
