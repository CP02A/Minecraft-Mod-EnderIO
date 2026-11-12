package com.enderio.enderio.client.content.travel;

import com.enderio.core.platform.client.ClientServices;
import com.enderio.enderio.content.travel.TravelHandler;
import net.minecraft.client.player.ClientInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

/**
 * Client input for block teleports. The right click hooks are gameplay hooks: the loader glue calls them for its
 * interaction events (NeoForge: {@code platform.neoforge.client.NeoForgeEnderIOClient}, physical client only, so on
 * an integrated server they also run for the server-side events, as before).
 */
public class TravelClientEventHandler {
    private static boolean LAST_JUMPING = false;
    private static boolean LAST_SNEAKING = false;
    private static int JUMP_COOLDOWN = 0;

    public static void register() {
        ClientServices.CLIENT.onMovementInputUpdate(TravelClientEventHandler::movementInputUpdate);
    }

    private static void movementInputUpdate(Player player, ClientInput clientInput) {
        Input input = clientInput.keyPresses;
        boolean isNewJump = input.jump() && !LAST_JUMPING;
        LAST_JUMPING = input.jump();
        boolean isNewCrouch = input.shift() && !LAST_SNEAKING;
        LAST_SNEAKING = input.shift();

        if (!player.onGround() || !TravelHandler.canBlockTeleport(player)) {
            JUMP_COOLDOWN = 0;
            return;
        }
        if (isNewJump) {
            boolean success = TravelHandler.blockElevatorTeleport(player.level(), player, Direction.UP, true);
            if (!success) {
                success = TravelHandler.blockTeleport(player.level(), player, true);
            }
            if (success) {
                JUMP_COOLDOWN = 7;
            } else {
                JUMP_COOLDOWN = 0;
            }
        } else if (isNewCrouch) {
            boolean success = TravelHandler.blockElevatorTeleport(player.level(), player, Direction.DOWN, true);
            if (!success) {
                TravelHandler.blockTeleport(player.level(), player, true);
            }
        }

        if (JUMP_COOLDOWN > 0) {
            JUMP_COOLDOWN -= 1;
            clientInput.keyPresses = new Input(input.forward(), input.backward(), input.left(), input.right(), false,
                    input.shift(), input.sprint());
        }
    }

    /**
     * Right click on nothing (NeoForge {@code PlayerInteractEvent.RightClickEmpty}).
     */
    public static void emptyClick(Player player, Level level, InteractionHand hand, ItemStack stack) {
        // Credit to castcrafter/travel_anchors
        if (TravelHandler.canBlockTeleport(player) && !player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && player
            .getItemInHand(InteractionHand.OFF_HAND)
            .isEmpty() && stack.isEmpty()) {
            if (TravelHandler.blockTeleport(level, player, true)) {
                player.swing(hand, SwingAnimation.DEFAULT, true);
                // TODO: 20.6: Is this important?
                //event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    /**
     * Right click on a block or with an item (NeoForge {@code PlayerInteractEvent.RightClickBlock} and
     * {@code RightClickItem}).
     *
     * @return true if a teleport happened: cancel the interaction with result {@code SUCCESS}.
     */
    public static boolean blockOrItemClick(Player player, Level level) {
        if (!TravelHandler.canBlockTeleport(player)) {
            return false;
        }

        return TravelHandler.blockTeleport(level, player, true);
    }
}
