package com.enderio.enderio.screenshottests.scene;

import com.enderio.core.client.gui.screen.EnderContainerScreen;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.check.ArgbImage;
import com.enderio.enderio.screenshottests.harness.ScreenshotRecorder;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Client-side helpers shared by the scenarios: deterministic world/client settings, camera placement, HUD and screens.
 * Only vanilla API and commands, so every loader behaves the same.
 */
public final class Shots {

    private static final double EYE_HEIGHT = 1.62;

    private Shots() {
    }

    /** Fixed time, weather and rules for the whole run. Call once after the world is open. */
    public static void prepareWorld(ClientTestContext context) {
        context.runCommand("gamerule advance_time false");
        context.runCommand("gamerule advance_weather false");
        context.runCommand("gamerule spawn_mobs false");
        context.runCommand("gamerule random_tick_speed 0");
        context.runCommand("gamerule send_command_feedback false");
        context.runCommand("difficulty peaceful");
        context.runCommand("time set 6000");
        context.runCommand("weather clear");
        context.runCommand("kill @e[type=!player]");

        context.runOnClient(Shots::applyClientOptions);
    }

    /** Client options that affect how screenshots look. Also written to options.txt by Gradle before the run. */
    public static void applyClientOptions(Minecraft minecraft) {
        var options = minecraft.options;
        options.pauseOnLostFocus = false;
        options.onboardAccessibility = false;
        options.fov().set(70);
        options.guiScale().set(2);
        options.bobView().set(false);
        options.cloudStatus().set(CloudStatus.OFF);
        options.particles().set(ParticleStatus.MINIMAL);
        options.chunkSectionFadeInTime().set(0.0);
        options.entityShadows().set(false);
    }

    /**
     * Moves the player so the camera (eyes) is at {@code eye} looking at {@code target}.
     *
     * @param gameMode {@code spectator} for scene shots (no hand, no collisions), {@code creative} when the hand or
     *                 block interaction is needed.
     */
    public static void camera(ClientTestContext context, Vec3 eye, Vec3 target, String gameMode) {
        Vec3 d = target.subtract(eye);
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horizontal));

        context.runCommand("gamemode " + gameMode + " @a");
        context.runCommand(String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", eye.x, eye.y - EYE_HEIGHT, eye.z, yaw, pitch));
        context.waitFor(mc -> mc.player != null && mc.player.position().distanceToSqr(eye.x, eye.y - EYE_HEIGHT, eye.z) < 0.01
            && Math.abs(mc.player.getXRot() - pitch) < 0.5f, 100, "camera at " + eye);
        if (gameMode.equals("creative")) {
            // Keep the creative player flying, as it is after a spectator shot: flying widens the FOV (FOV effects), so
            // a creative shot would otherwise depend on which scenario ran before it. A player standing on the ground
            // stops flying on its next tick, hence the onGround and velocity reset.
            context.runOnServer(server -> server.getPlayerList().getPlayers().forEach(player -> {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }));
            context.runOnClient(mc -> {
                mc.player.getAbilities().flying = true;
                mc.player.setOnGround(false);
                mc.player.setDeltaMovement(Vec3.ZERO);
            });
        }

        context.waitTicks(2);
    }

    public static void hud(ClientTestContext context, boolean visible) {
        context.runOnClient(mc -> {
            if (mc.gui.hud.isHidden() == visible) {
                mc.gui.hud.toggle();
            }

            mc.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Right-clicks a block with an empty hand (like a player) and waits for its container screen. */
    public static void openBlockScreen(ClientTestContext context, BlockPos pos, Direction face) {
        context.runOnClient(mc -> {
            var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        });
        context.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>, 100, "container screen for " + pos);
        context.waitTicks(5);
    }

    /**
     * Uses the held item on a block face from the client, like a player's right click (sent to the server as a use
     * packet, so item hooks such as the yeta wrench run on both sides). Does not wait for a screen.
     */
    public static void useHeldItemOn(ClientTestContext context, BlockPos pos, Direction face) {
        context.runOnClient(mc -> {
            var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        });
        context.waitTicks(3);
    }

    /**
     * Waits until the server-held item is in the client's main hand, then right-clicks it in the air while sneaking
     * (filters open their screen on sneak + use) and waits for the container screen.
     */
    public static void openHeldItemScreen(ClientTestContext context, ItemStack expected) {
        context.waitFor(mc -> mc.player != null && ItemStack.isSameItem(mc.player.getMainHandItem(), expected), 100,
            "client holds " + expected);
        context.runOnServer(server -> server.getPlayerList().getPlayers().forEach(player -> {
            player.setShiftKeyDown(true);
            try {
                player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            } finally {
                // Also when use fails: a player left sneaking cannot open the next scenario's machine screens.
                player.setShiftKeyDown(false);
            }
        }));
        context.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>, 100, "container screen for " + expected);
        context.waitTicks(5);
    }

    /**
     * Puts the mouse over a slot of the open container screen (by menu slot index), so its tooltip shows.
     */
    public static void hoverSlot(ClientTestContext context, int slotIndex) {
        int[] pos = context.computeOnClient(mc -> {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                throw new IllegalStateException("No container screen open: " + mc.gui.screen());
            }
            Slot slot = screen.getMenu().getSlot(slotIndex);
            int[] origin = containerOrigin(screen);
            return new int[] { origin[0] + slot.x + 8, origin[1] + slot.y + 8 };
        });
        mouse(context, pos[0], pos[1]);
        context.waitTicks(3);
    }

    /**
     * The top left corner of a container screen's image. Loader-neutral: vanilla's {@code leftPos}/{@code topPos} have
     * public getters only on NeoForge, so vanilla screens are read reflectively (26.x is not obfuscated).
     */
    public static int[] containerOrigin(AbstractContainerScreen<?> screen) {
        if (screen instanceof EnderContainerScreen<?> enderScreen) {
            return new int[] { enderScreen.getGuiLeft(), enderScreen.getGuiTop() };
        }

        try {
            var left = AbstractContainerScreen.class.getDeclaredField("leftPos");
            var top = AbstractContainerScreen.class.getDeclaredField("topPos");
            left.setAccessible(true);
            top.setAccessible(true);
            return new int[] { left.getInt(screen), top.getInt(screen) };
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the position of " + screen, e);
        }
    }

    public static void closeScreen(ClientTestContext context) {
        context.runOnClient(mc -> {
            if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) {
                mc.player.closeContainer();
            } else {
                mc.gui.setScreen(null);
            }
        });
        context.waitFor(mc -> mc.gui.screen() == null, 100, "screen closed");
    }

    /** Opens a screen created on the client thread and waits until it is shown. */
    public static void openScreen(ClientTestContext context, Function<Minecraft, Screen> factory) {
        context.runOnClient(mc -> mc.gui.setScreen(factory.apply(mc)));
        context.waitFor(mc -> mc.gui.screen() != null, 100, "screen opened");
        context.waitTicks(5);
    }

    /**
     * Puts the mouse cursor at a position in GUI coordinates (as screens see it), so hover effects are deterministic.
     * Screens otherwise see wherever the real cursor is.
     */
    public static void mouse(ClientTestContext context, double guiX, double guiY) {
        context.runOnClient(mc -> {
            var window = mc.getWindow();
            double x = guiX * window.getScreenWidth() / window.getGuiScaledWidth();
            double y = guiY * window.getScreenHeight() / window.getGuiScaledHeight();
            mc.mouseHandler.setIgnoreFirstMove();
            mc.mouseHandler.onMove(window.handle(), x, y, 0, 0);
        });
        context.waitTicks(2);
    }

    /** Switches between first person and the third person views. */
    public static void cameraType(ClientTestContext context, CameraType type) {
        context.runOnClient(mc -> mc.options.setCameraType(type));
        context.waitTicks(2);
    }

    /**
     * Captures the current frame for pixel assertions in a scenario (not written or compared; use
     * {@link ClientTestContext#takeScreenshot} for that). Waits by ticks, so it works with drivers whose game loop is
     * paused while the test thread runs (Fabric).
     */
    public static ArgbImage capture(ClientTestContext context) {
        CompletableFuture<ArgbImage> capture = context.computeOnClient(ScreenshotRecorder::capture);
        context.waitFor(mc -> capture.isDone(), ClientTestContext.DEFAULT_TIMEOUT_TICKS, "frame capture");
        return capture.join();
    }
}
