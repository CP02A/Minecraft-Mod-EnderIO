package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.glass.GlassBlocks;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/** Glass variants (plain and dyed), painted blocks with different paints and the decoration blocks. */
public final class DecorationScenario implements ScreenshotScenario {

    private record Painted(Supplier<? extends Block> block, Block paint, Block secondPaint) {
    }

    private static final List<Painted> PAINTED = List.of(
        new Painted(EIOBlocks.PAINTED_FENCE, Blocks.OAK_PLANKS, null),
        new Painted(EIOBlocks.PAINTED_FENCE_GATE, Blocks.BIRCH_PLANKS, null),
        new Painted(EIOBlocks.PAINTED_STAIRS, Blocks.STONE_BRICKS, null),
        new Painted(EIOBlocks.PAINTED_SLAB, Blocks.OAK_PLANKS, Blocks.STONE),
        new Painted(EIOBlocks.PAINTED_TRAPDOOR, Blocks.SPRUCE_PLANKS, null),
        new Painted(EIOBlocks.PAINTED_CRAFTING_TABLE, Blocks.BRICKS, null),
        new Painted(EIOBlocks.PAINTED_WALL, Blocks.MOSSY_COBBLESTONE, null),
        new Painted(EIOBlocks.PAINTED_GLOWSTONE, Blocks.QUARTZ_BLOCK, null),
        new Painted(EIOBlocks.PAINTED_REDSTONE_BLOCK, Blocks.LAPIS_BLOCK, null),
        new Painted(EIOBlocks.PAINTED_WOODEN_PRESSURE_PLATE, Blocks.ACACIA_PLANKS, null));

    private static final List<Supplier<? extends Block>> DECOR = List.of(
        EIOBlocks.DARK_STEEL_BARS, EIOBlocks.END_STEEL_BARS, EIOBlocks.REINFORCED_OBSIDIAN, EIOBlocks.VOID_CHASSIS,
        EIOBlocks.ENSOULED_CHASSIS, EIOBlocks.INDUSTRIAL_INSULATION, EIOBlocks.SOUL_CHAIN, EIOBlocks.ENDERMAN_HEAD,
        EIOBlocks.CONDUCTIVE_ALLOY_BLOCK, EIOBlocks.ENERGETIC_ALLOY_BLOCK, EIOBlocks.VIBRANT_ALLOY_BLOCK,
        EIOBlocks.DARK_STEEL_BLOCK, EIOBlocks.SOULARIUM_BLOCK, EIOBlocks.END_STEEL_BLOCK);

    @Override
    public String name() {
        return "decoration";
    }

    @Override
    public List<String> screenshots() {
        return List.of("decoration", "decoration_glass");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();

            // Glass: one column per variant (sorted, the registry map has no stable order), plain below, dyed above,
            // with a stone wall behind so transparency is visible.
            var glass = EIOBlocks.GLASS_BLOCKS.values().stream()
                .sorted(Comparator.comparing((GlassBlocks g) -> g.getGlassIdentifier().glassName()))
                .toList();
            DyeColor[] colors = DyeColor.values();
            int startX = -glass.size() / 2;
            for (int i = 0; i < glass.size(); i++) {
                int x = startX + i;
                scene.block(x, 0, 0, glass.get(i).CLEAR.get());
                scene.block(x, 1, 0, glass.get(i).COLORS.get(colors[i % colors.length]).get());
                scene.block(x, 0, -1, Blocks.STONE_BRICKS);
                scene.block(x, 1, -1, Blocks.STONE_BRICKS);
            }

            for (int i = 0; i < PAINTED.size(); i++) {
                var painted = PAINTED.get(i);
                scene.painted(-PAINTED.size() + 2 * i, 0, 3, painted.block().get(), painted.paint(), painted.secondPaint());
            }

            for (int i = 0; i < DECOR.size(); i++) {
                scene.block(-DECOR.size() + 2 * i + 1, 0, 6, DECOR.get(i).get(), Direction.SOUTH);
            }
        });

        Shots.hud(context, false);
        context.waitTicks(10);

        Scene scene = context.computeOnServer(Scene::of);
        Shots.camera(context, scene.center(0, 6, 14), scene.center(0, 0, 3), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("decoration");

        Shots.camera(context, scene.center(0, 1, 4), scene.center(0, 0.5, 0), "spectator");
        context.waitForChunksRendered();
        context.takeScreenshot("decoration_glass");
    }
}
