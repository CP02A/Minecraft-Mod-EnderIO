package com.enderio.enderio.content.conduits.bundle;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import com.enderio.enderio.content.conduits.menu.ConduitMenu;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;

public class ConduitSpectatorOpenScreenEvent {

    // Opening the conduit GUI allows spectators to open conduit gui while still
    // considering their selected conduit type.
    // we could probably have just opened any conduit to start but I think the
    // attention to detail is nice.
    /**
     * Called when a player right-clicks a block.
     *
     * @param useItemDenied whether another handler already denied using the held item.
     * @return true to cancel the interaction with {@link InteractionResult#SUCCESS}.
     */
    public static boolean onRightClick(Player player, Level level, BlockPos pos, BlockHitResult hit, boolean useItemDenied) {
        if (useItemDenied || !player.isSpectator()) {
            return false;
        }

        BlockState state = level.getBlockState(hit.getBlockPos());

        if (state.is(EIOBlocks.CONDUIT_BUNDLE)) {
            if (level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity conduitBundle) {
                // TODO: The connection shouldn't include the plate.. if we hit the plate open
                // the first conduit?
                var conduitConnection = conduitBundle.getShape().getConnectionFromHit(pos, hit);

                if (conduitConnection != null) {
                    if (conduitBundle.canOpenScreen(conduitConnection.getSecond(), conduitConnection.getFirst())) {
                        if (player instanceof ServerPlayer serverPlayer) {
                            ConduitMenu.openConduitMenu(serverPlayer, conduitBundle, conduitConnection.getFirst(),
                                    conduitConnection.getSecond());
                        }

                        return true;
                    }
                }
            }
        }

        return false;
    }
}
