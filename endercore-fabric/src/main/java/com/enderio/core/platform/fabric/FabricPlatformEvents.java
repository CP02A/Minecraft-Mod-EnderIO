package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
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
     * Teleport hook (NeoForge: {@code EntityTeleportEvent}; Fabric API has no teleport event). Fired by
     * {@link #fireEntityTeleport} for Ender IO's own teleports and by endercore's teleport mixins for exactly the
     * vanilla teleports NeoForge 26.3 reports (see {@link TeleportCause}): player ender pearls, random teleports
     * from a consumed item (chorus fruit, by players and foxes) and endermen, shulkers, {@code /tp} and
     * {@code /spreadplayers}. Other random teleports (cats, other mods' {@code randomTeleport} calls) do not fire it,
     * as on NeoForge. Callbacks run in order; each gets the target the previous one returned, and returning null
     * cancels the teleport. Listeners such as the inhibitor obelisk register here.
     */
    public static final Event<EntityTeleport> ENTITY_TELEPORT = EventFactory.createArrayBacked(EntityTeleport.class,
        callbacks -> (entity, level, target, cause) -> {
            Vec3 current = target;
            for (EntityTeleport callback : callbacks) {
                current = callback.onTeleport(entity, level, current, cause);
                if (current == null) {
                    return null;
                }
            }

            return current;
        });

    @FunctionalInterface
    public interface EntityTeleport {
        /**
         * @return the (possibly changed) target, or null to cancel the teleport.
         */
        @Nullable
        Vec3 onTeleport(Entity entity, ServerLevel level, Vec3 target, TeleportCause cause);
    }

    /** What started a teleport (NeoForge: the {@code EntityTeleportEvent} subclass). */
    public enum TeleportCause {
        /** A mod teleport ({@link #fireEntityTeleport}; NeoForge: the base event). */
        MOD,
        /** A player's landing ender pearl ({@code EntityTeleportEvent.EnderPearl}). */
        ENDER_PEARL,
        /**
         * A random teleport from a consumed item's {@code teleport_randomly} effect: chorus fruit, eaten by a player or
         * a fox ({@code EntityTeleportEvent.ItemConsumption}).
         */
        ITEM_CONSUMPTION,
        /** An enderman's random teleport or a shulker's teleport ({@code EntityTeleportEvent.EnderEntity}). */
        ENDER_ENTITY,
        /** {@code /tp} and {@code /teleport} ({@code EntityTeleportEvent.TeleportCommand}). */
        COMMAND,
        /** {@code /spreadplayers} ({@code EntityTeleportEvent.SpreadPlayersCommand}). */
        SPREAD_PLAYERS_COMMAND;

        /** Whether a command started the teleport ({@code /tp} or {@code /spreadplayers}). */
        public boolean isCommand() {
            return this == COMMAND || this == SPREAD_PLAYERS_COMMAND;
        }
    }

    /** Set while a consumed item's {@code teleport_randomly} effect runs (NeoForge passes the consumed stack). */
    private static final ThreadLocal<Boolean> ITEM_CONSUMPTION_TELEPORT = ThreadLocal.withInitial(() -> false);

    /**
     * Runs a consumed item's random teleport so that {@link #randomTeleportCause} reports
     * {@link TeleportCause#ITEM_CONSUMPTION}; used by {@code TeleportRandomlyConsumeEffectMixin}.
     */
    @ApiStatus.Internal
    public static boolean runItemConsumptionTeleport(BooleanSupplier teleport) {
        boolean previous = ITEM_CONSUMPTION_TELEPORT.get();
        ITEM_CONSUMPTION_TELEPORT.set(true);
        try {
            return teleport.getAsBoolean();
        } finally {
            ITEM_CONSUMPTION_TELEPORT.set(previous);
        }
    }

    /**
     * The cause NeoForge reports for {@code LivingEntity#randomTeleport} (its {@code checkPositionAndTeleport} patch):
     * a consumed item, else an enderman, else none (no event).
     */
    @ApiStatus.Internal
    public static @Nullable TeleportCause randomTeleportCause(LivingEntity entity) {
        if (ITEM_CONSUMPTION_TELEPORT.get()) {
            return TeleportCause.ITEM_CONSUMPTION;
        }

        return entity instanceof Enderman ? TeleportCause.ENDER_ENTITY : null;
    }

    /** Fires {@link #ENTITY_TELEPORT}; used by the vanilla teleport mixins. */
    public static @Nullable Vec3 fireTeleport(Entity entity, ServerLevel level, Vec3 target, TeleportCause cause) {
        return ENTITY_TELEPORT.invoker().onTeleport(entity, level, target, cause);
    }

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

    @Override
    public void onDatapackSync(DatapackSync callback) {
        // Fabric calls this once per player, both on join and after /reload.
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register(
            (player, joined) -> callback.onSync(player.level().getServer(), player));
    }

    @Override
    public @Nullable Vec3 fireEntityTeleport(Entity entity, ServerLevel level, Vec3 target) {
        return fireTeleport(entity, level, target, TeleportCause.MOD);
    }
}
