package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Lifecycle hooks on Fabric API events. Player ticks come from Ender IO's own mixin
 * ({@code PlayerTickMixin}), as Fabric API has no player tick event.
 * <p>
 * Common setup: Fabric has no "all mods constructed" event, so the tasks run from endercore's {@code client} /
 * {@code server} entry point, which Fabric Loader calls after every mod's {@code main} entry point.
 */
public final class FabricPlatformEvents implements PlatformEvents {
    static final PendingRegistrations<Runnable> COMMON_SETUP = new PendingRegistrations<>("common setup tasks");
    private static final List<Consumer<Player>> PLAYER_TICK_START = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Player>> PLAYER_TICK_END = new CopyOnWriteArrayList<>();

    /**
     * Runs the queued common setup tasks once; later {@link #onCommonSetup} calls fail as on NeoForge.
     */
    static void runCommonSetup() {
        if (!COMMON_SETUP.isClosed()) {
            COMMON_SETUP.replay(Runnable::run);
        }
    }

    /**
     * Called by {@code PlayerTickMixin} at the start and end of {@code Player#tick}.
     */
    public static void firePlayerTick(TickPhase phase, Player player) {
        for (Consumer<Player> callback : phase == TickPhase.START ? PLAYER_TICK_START : PLAYER_TICK_END) {
            callback.accept(player);
        }
    }

    @Override
    public void onCommonSetup(Runnable task) {
        COMMON_SETUP.add(task);
    }

    @Override
    public void onServerStarting(Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTING.register(callback::accept);
    }

    @Override
    public void onServerStarted(Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTED.register(callback::accept);
    }

    @Override
    public void onServerStopping(Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STOPPING.register(callback::accept);
    }

    @Override
    public void onServerStopped(Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STOPPED.register(callback::accept);
    }

    @Override
    public void onServerTick(TickPhase phase, Consumer<MinecraftServer> callback) {
        switch (phase) {
        case START -> ServerTickEvents.START_SERVER_TICK.register(callback::accept);
        case END -> ServerTickEvents.END_SERVER_TICK.register(callback::accept);
        }
    }

    @Override
    public void onServerLevelTick(TickPhase phase, Consumer<ServerLevel> callback) {
        switch (phase) {
        case START -> ServerTickEvents.START_LEVEL_TICK.register(callback::accept);
        case END -> ServerTickEvents.END_LEVEL_TICK.register(callback::accept);
        }
    }

    @Override
    public void onPlayerTick(TickPhase phase, Consumer<Player> callback) {
        (phase == TickPhase.START ? PLAYER_TICK_START : PLAYER_TICK_END).add(callback);
    }

    @Override
    public void onPlayerLoggedIn(Consumer<ServerPlayer> callback) {
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> callback.accept(listener.player));
    }

    @Override
    public void onPlayerLoggedOut(Consumer<ServerPlayer> callback) {
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> callback.accept(listener.player));
    }

    @Override
    public void onRegisterCommands(CommandRegistration callback) {
        CommandRegistrationCallback.EVENT.register(callback::register);
    }

    @Override
    public void onTagsLoaded(TagsLoaded callback) {
        CommonLifecycleEvents.TAGS_LOADED.register(callback::onTagsLoaded);
    }

    @Override
    public void addServerReloadListener(Identifier id, PreparableReloadListener listener) {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(id, listener);
    }
}
