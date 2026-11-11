package com.enderio.core.platform.neoforge;

import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.function.Consumer;

/**
 * Game-bus events are subscribed directly on {@link NeoForge#EVENT_BUS}. Mod-bus events (common setup) are queued
 * and run by {@link NeoForgeModBusHooks}.
 */
public final class NeoForgePlatformEvents implements PlatformEvents {
    static final PendingRegistrations<Runnable> COMMON_SETUP = new PendingRegistrations<>("common setup tasks");

    @Override
    public void onCommonSetup(Runnable task) {
        COMMON_SETUP.add(task);
    }

    @Override
    public void onServerStarting(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, e -> callback.accept(e.getServer()));
    }

    @Override
    public void onServerStarted(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> callback.accept(e.getServer()));
    }

    @Override
    public void onServerStopping(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> callback.accept(e.getServer()));
    }

    @Override
    public void onServerStopped(Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> callback.accept(e.getServer()));
    }

    @Override
    public void onServerTick(TickPhase phase, Consumer<MinecraftServer> callback) {
        switch (phase) {
        case START -> NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, e -> callback.accept(e.getServer()));
        case END -> NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> callback.accept(e.getServer()));
        }
    }

    @Override
    public void onServerLevelTick(TickPhase phase, Consumer<ServerLevel> callback) {
        Consumer<LevelTickEvent> listener = e -> {
            if (e.getLevel() instanceof ServerLevel serverLevel) {
                callback.accept(serverLevel);
            }
        };

        switch (phase) {
        case START -> NeoForge.EVENT_BUS.addListener(LevelTickEvent.Pre.class, listener::accept);
        case END -> NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, listener::accept);
        }
    }

    @Override
    public void onPlayerTick(TickPhase phase, Consumer<Player> callback) {
        switch (phase) {
        case START -> NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, e -> callback.accept(e.getEntity()));
        case END -> NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> callback.accept(e.getEntity()));
        }
    }

    @Override
    public void onPlayerLoggedIn(Consumer<ServerPlayer> callback) {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) {
                callback.accept(player);
            }
        });
    }

    @Override
    public void onPlayerLoggedOut(Consumer<ServerPlayer> callback) {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player) {
                callback.accept(player);
            }
        });
    }

    @Override
    public void onRegisterCommands(CommandRegistration callback) {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class,
            e -> callback.register(e.getDispatcher(), e.getBuildContext(), e.getCommandSelection()));
    }

    @Override
    public void onTagsLoaded(TagsLoaded callback) {
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.ServerDataLoad.class,
            e -> callback.onTagsLoaded(e.getRegistries(), false));
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.ClientPacketReceived.class,
            e -> callback.onTagsLoaded(e.getRegistries(), true));
    }

    @Override
    public void addServerReloadListener(Identifier id, PreparableReloadListener listener) {
        NeoForge.EVENT_BUS.addListener(AddServerReloadListenersEvent.class, e -> e.addListener(id, listener));
    }

    @Override
    public void onDatapackSync(DatapackSync callback) {
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class,
            e -> callback.onSync(e.getPlayerList().getServer(), e.getPlayer()));
    }

    @Override
    public @Nullable Vec3 fireEntityTeleport(Entity entity, ServerLevel level, Vec3 target) {
        EntityTeleportEvent event = new EntityTeleportEvent(entity, level, target.x(), target.y(), target.z());
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return null;
        }

        return new Vec3(event.getTargetX(), event.getTargetY(), event.getTargetZ());
    }
}
