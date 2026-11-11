package com.enderio.core.platform;

import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.player.Player;

import java.util.function.Consumer;

/**
 * Lifecycle and tick hooks that both loaders offer as events.
 * <p>
 * Shared code registers plain callbacks here instead of using {@code @SubscribeEvent}. Gameplay events (block
 * break, item use, entity interaction, ...) are not part of this service: their handler bodies move to Ender IO hook
 * methods that a NeoForge subscriber and a Fabric callback or mixin both call (plan phase 3a).
 * <p>
 * Callbacks registered here run for the whole game, not per mod. Register them during mod construction or setup.
 */
public interface PlatformEvents {

    /**
     * Runs {@code task} on the main thread once registries are frozen (NeoForge: {@code FMLCommonSetupEvent} work
     * queue; Fabric: at the end of the mod initializer).
     *
     * @throws IllegalStateException if common setup has already run.
     */
    void onCommonSetup(Runnable task);

    void onServerStarting(Consumer<MinecraftServer> callback);

    void onServerStarted(Consumer<MinecraftServer> callback);

    void onServerStopping(Consumer<MinecraftServer> callback);

    void onServerStopped(Consumer<MinecraftServer> callback);

    void onServerTick(TickPhase phase, Consumer<MinecraftServer> callback);

    void onServerLevelTick(TickPhase phase, Consumer<ServerLevel> callback);

    /**
     * Player tick on both logical sides (check {@code player.level().isClientSide()}).
     * On Fabric this is backed by an Ender IO mixin, as Fabric API has no player tick event.
     */
    void onPlayerTick(TickPhase phase, Consumer<Player> callback);

    void onPlayerLoggedIn(Consumer<ServerPlayer> callback);

    void onPlayerLoggedOut(Consumer<ServerPlayer> callback);

    void onRegisterCommands(CommandRegistration callback);

    /**
     * Called when tags are (re)loaded, on the server after a datapack load and on the client when tags arrive.
     */
    void onTagsLoaded(TagsLoaded callback);

    /**
     * Adds a server data reload listener (NeoForge {@code AddServerReloadListenersEvent}, Fabric
     * {@code ResourceLoader}). The id must use the mod's own namespace.
     */
    void addServerReloadListener(Identifier id, PreparableReloadListener listener);

    /**
     * Called when the server sends datapack contents to clients: for one player that joins (NeoForge
     * {@code OnDatapackSyncEvent} with a player, Fabric {@code SYNC_DATA_PACK_CONTENTS}), or for all players after
     * {@code /reload} ({@code player} is null on NeoForge; Fabric calls once per player).
     */
    void onDatapackSync(DatapackSync callback);

    /**
     * Lets other mods react to an entity teleport that Ender IO performs (NeoForge: posts an
     * {@code EntityTeleportEvent}, which can cancel it or change the target).
     *
     * @return the (possibly changed) target, or null if the teleport was cancelled.
     */
    @Nullable
    Vec3 fireEntityTeleport(Entity entity, ServerLevel level, Vec3 target);

    enum TickPhase {
        /** Before the vanilla tick logic ({@code Pre} events, Fabric {@code START_*}). */
        START,
        /** After the vanilla tick logic ({@code Post} events, Fabric {@code END_*}). */
        END
    }

    @FunctionalInterface
    interface CommandRegistration {
        void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context,
            Commands.CommandSelection selection);
    }

    @FunctionalInterface
    interface DatapackSync {
        /**
         * @param player the player to sync to, or null for every player on the server.
         */
        void onSync(MinecraftServer server, @Nullable ServerPlayer player);
    }

    @FunctionalInterface
    interface TagsLoaded {
        /**
         * @param clientSide true when the client received tags from a server.
         */
        void onTagsLoaded(RegistryAccess registries, boolean clientSide);
    }
}
