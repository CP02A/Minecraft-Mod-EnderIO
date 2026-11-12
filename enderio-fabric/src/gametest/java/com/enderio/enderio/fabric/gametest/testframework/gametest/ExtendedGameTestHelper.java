package com.enderio.enderio.fabric.gametest.testframework.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The part of NeoForge testframework's {@code ExtendedGameTestHelper} that Ender IO's shared game tests use, built on
 * the vanilla helper (same behaviour where vanilla has the method).
 */
public class ExtendedGameTestHelper extends GameTestHelper {
    public ExtendedGameTestHelper(GameTestInfo info) {
        super(info);
    }

    /** NeoForge: a ticking mock player with a mock connection, in the test's level. */
    public ServerPlayer makeTickingMockServerPlayerInLevel(GameType gameType) {
        ServerPlayer player = makeMockServerPlayerInLevel();
        player.gameMode.changeGameModeForPlayer(gameType);
        return player;
    }

    public Player makeMockPlayer() {
        return makeMockPlayer(GameType.CREATIVE);
    }

    public void useOn(BlockPos pos, ItemStack item, Player player, Direction direction) {
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos absolute = absolutePos(pos);
        item.useOn(new UseOnContext(getLevel(), player, InteractionHand.MAIN_HAND, item,
            new BlockHitResult(Vec3.atCenterOf(absolute), direction, absolute, false)));
    }

    public <T extends BlockEntity> T getBlockEntity(int x, int y, int z, Class<T> type) {
        return getBlockEntity(new BlockPos(x, y, z), type);
    }

    public void assertContainerEmpty(int x, int y, int z) {
        assertContainerEmpty(new BlockPos(x, y, z));
    }

    public void assertNotNull(@Nullable Object value, String message) {
        assertTrue(value != null, message);
    }
}
