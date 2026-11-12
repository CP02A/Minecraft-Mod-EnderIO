package com.enderio.modded_conduits.gametests;

import appeng.api.AECapabilities;
import appeng.api.ids.AEBlockIds;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.modded_conduits.common.modules.appeng.AE2ConduitsModule;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

@ForEachTest(groups = "modded_conduits.ae2")
public class AE2ConduitTests {

    private static final UUID FAKE_PLAYER_UUID = UUID.fromString("5d0f3e0c-7d8b-4f4e-9a55-0b3f3c6a2e11");

    private static final BlockPos LEFT = new BlockPos(0, 0, 0);
    private static final BlockPos CONDUIT = new BlockPos(1, 0, 0);
    private static final BlockPos RIGHT = new BlockPos(2, 0, 0);

    @GameTest(timeoutTicks = 200)
    @TestHolder(description = "An ME conduit between two ME interfaces joins their AE2 grid nodes into one grid.")
    public static void meConduitJoinsGrids(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 1, 1));

        test.onGameTest(helper -> {
            var meInterface = BuiltInRegistries.BLOCK.getValue(AEBlockIds.INTERFACE).defaultBlockState();

            helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(LEFT, meInterface);
                    helper.setBlock(RIGHT, meInterface);
                })
                // AE2 creates grid nodes on the tick after placement.
                .thenWaitUntil(() -> {
                    helper.assertTrue(grid(helper, LEFT, Direction.EAST) != null, "left interface has a grid");
                    helper.assertTrue(grid(helper, RIGHT, Direction.WEST) != null, "right interface has a grid");
                })
                .thenExecute(() -> helper.assertTrue(grid(helper, LEFT, Direction.EAST) != grid(helper, RIGHT, Direction.WEST),
                    "interfaces are separate grids before the conduit is placed"))
                .thenExecute(() -> placeMeConduit(helper, CONDUIT))
                .thenWaitUntil(() -> {
                    IGrid left = grid(helper, LEFT, Direction.EAST);
                    IGrid right = grid(helper, RIGHT, Direction.WEST);
                    helper.assertTrue(left != null && left == right, "interfaces share one grid through the ME conduit");
                })
                .thenExecute(() -> {
                    IGrid grid = grid(helper, LEFT, Direction.EAST);
                    IGrid conduitGrid = grid(helper, CONDUIT, Direction.WEST);
                    helper.assertTrue(conduitGrid == grid, "the ME conduit's node is in the same grid");
                    helper.assertValueEqual(grid.size(), 3, "grid nodes (two interfaces and the conduit)");
                })
                .thenSucceed();
        });
    }

    private static void placeMeConduit(ExtendedGameTestHelper helper, BlockPos relativePos) {
        var level = helper.getLevel();
        var conduit = level.registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(AE2ConduitsModule.NORMAL);
        var stack = ConduitBlockItem.getStackFor(conduit, 1);
        var player = FakePlayerFactory.get(level, new GameProfile(FAKE_PLAYER_UUID, "[EnderIO]"));
        var pos = helper.absolutePos(relativePos);
        var blockItem = (BlockItem) stack.getItem();
        blockItem.place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false)));
        helper.assertTrue(level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle && bundle.hasConduitStrict(conduit),
            "ME conduit placed");
    }

    @Nullable
    private static IGrid grid(ExtendedGameTestHelper helper, BlockPos relativePos, Direction side) {
        var host = helper.getLevel().getCapability(AECapabilities.IN_WORLD_GRID_NODE_HOST, helper.absolutePos(relativePos), null);
        if (host == null) {
            return null;
        }

        IGridNode node = host.getGridNode(side);
        return node == null ? null : node.getGrid();
    }
}
