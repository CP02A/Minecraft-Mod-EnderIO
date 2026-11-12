package com.enderio.enderio.fabric.gametest;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.platform.fabric.FabricPlatformEvents.TeleportCause;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * endercore-fabric's vanilla teleport hooks fire {@link FabricPlatformEvents#ENTITY_TELEPORT} for exactly the teleports
 * NeoForge 26.3 reports through {@code EntityTeleportEvent}, with the matching cause, and a cancelled teleport behaves
 * as on NeoForge.
 */
public class TeleportHookGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Every teleport hook call per entity, in order. */
    private static final Map<UUID, List<TeleportCause>> TELEPORTS = new ConcurrentHashMap<>();
    /** Entities whose teleports the test listener cancels. */
    private static final Set<UUID> CANCEL = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    private static synchronized void listen() {
        if (!listening) {
            listening = true;
            FabricPlatformEvents.ENTITY_TELEPORT.register((entity, level, target, cause) -> {
                TELEPORTS.computeIfAbsent(entity.getUUID(), id -> new CopyOnWriteArrayList<>()).add(cause);
                return CANCEL.contains(entity.getUUID()) ? null : target;
            });
        }
    }

    private static List<TeleportCause> teleports(Entity entity) {
        return TELEPORTS.getOrDefault(entity.getUUID(), List.of());
    }

    private static void floor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    // region Random teleports

    @GameTest
    public void randomTeleportOfOtherMobsFiresNothing(GameTestHelper helper) {
        listen();
        floor(helper, 5);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        boolean teleported = pig.randomTeleport(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, false,
            BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO);
        helper.assertTrue(teleported, "the pig teleported");
        // NeoForge fires its event only for a consumed item or an enderman (LivingEntity#checkPositionAndTeleport).
        helper.assertValueEqual(teleports(pig), List.of(), "teleport hook calls");
        helper.succeed();
    }

    @GameTest
    public void endermanRandomTeleportIsAnEnderEntityTeleport(GameTestHelper helper) {
        listen();
        floor(helper, 5);
        Enderman enderman = helper.spawnWithNoFreeWill(EntityTypes.ENDERMAN, new BlockPos(3, 1, 3));
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        boolean teleported = enderman.randomTeleport(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, false,
            BlockTags.ENDERMAN_DOES_NOT_TELEPORT_TO);
        helper.assertTrue(teleported, "the enderman teleported");
        helper.assertValueEqual(teleports(enderman), List.of(TeleportCause.ENDER_ENTITY), "teleport hook calls");

        // Cancelled: randomTeleport fails and the enderman stays.
        CANCEL.add(enderman.getUUID());
        Vec3 before = enderman.position();
        BlockPos other = helper.absolutePos(new BlockPos(3, 1, 3));
        boolean again = enderman.randomTeleport(other.getX() + 0.5, other.getY(), other.getZ() + 0.5, false,
            BlockTags.ENDERMAN_DOES_NOT_TELEPORT_TO);
        helper.assertFalse(again, "a cancelled random teleport fails");
        helper.assertValueEqual(enderman.position(), before, "position after a cancelled teleport");
        helper.succeed();
    }

    @GameTest
    public void chorusFruitTeleportIsAnItemConsumptionTeleport(GameTestHelper helper) {
        listen();
        floor(helper, 5);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 1, 2));
        var effect = new TeleportRandomlyConsumeEffect();
        // The target is random; retry until one is valid (each failed attempt fires nothing).
        boolean teleported = false;
        for (int i = 0; i < 50 && !teleported; i++) {
            teleported = effect.apply(helper.getLevel(), new ItemStack(Items.CHORUS_FRUIT), pig);
        }

        helper.assertTrue(teleported, "the chorus fruit effect teleported the pig");
        helper.assertValueEqual(teleports(pig), List.of(TeleportCause.ITEM_CONSUMPTION), "teleport hook calls");
        pig.discard();
        helper.succeed();
    }

    // endregion

    // region Shulkers

    private static boolean teleportSomewhere(Shulker shulker) {
        try {
            Method method = Shulker.class.getDeclaredMethod("teleportSomewhere");
            method.setAccessible(true);
            return (boolean) method.invoke(shulker);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest
    public void shulkerTeleportIsAnEnderEntityTeleport(GameTestHelper helper) {
        listen();
        floor(helper, 8);
        Shulker shulker = helper.spawn(EntityTypes.SHULKER, new BlockPos(3, 1, 3));
        // Five random attempts per call; retry until one finds a surface.
        boolean teleported = false;
        for (int i = 0; i < 400 && !teleported; i++) {
            teleported = teleportSomewhere(shulker);
        }

        helper.assertTrue(teleported, "the shulker teleported");
        helper.assertValueEqual(teleports(shulker), List.of(TeleportCause.ENDER_ENTITY), "teleport hook calls");
        shulker.discard();
        helper.succeed();
    }

    @GameTest
    public void cancelledShulkerTeleportKeepsTheShulker(GameTestHelper helper) {
        listen();
        floor(helper, 8);
        Shulker shulker = helper.spawn(EntityTypes.SHULKER, new BlockPos(3, 1, 3));
        CANCEL.add(shulker.getUUID());
        BlockPos before = shulker.blockPosition();
        for (int i = 0; i < 400 && teleports(shulker).isEmpty(); i++) {
            helper.assertFalse(teleportSomewhere(shulker), "a cancelled shulker teleport fails");
        }

        helper.assertFalse(teleports(shulker).isEmpty(), "the shulker tried to teleport");
        helper.assertValueEqual(shulker.blockPosition(), before, "position after a cancelled teleport");
        shulker.discard();
        helper.succeed();
    }

    // endregion

    // region Commands

    private static void run(GameTestHelper helper, String command) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput()
            .withLevel(helper.getLevel()), command);
    }

    @GameTest
    public void teleportCommandFiresTheTeleportHook(GameTestHelper helper) {
        listen();
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        run(helper, "tp " + pig.getStringUUID() + " " + target.getX() + " " + target.getY() + " " + target.getZ());
        helper.assertValueEqual(teleports(pig), List.of(TeleportCause.COMMAND), "teleport hook calls");
        helper.succeed();
    }

    @GameTest
    public void spreadPlayersFiresTheTeleportHook(GameTestHelper helper) {
        listen();
        floor(helper, 5);
        Pig moved = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));
        Pig kept = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        CANCEL.add(kept.getUUID());
        Vec3 keptBefore = kept.position();
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));
        run(helper, "spreadplayers " + center.getX() + " " + center.getZ() + " 0 2 false " + moved.getStringUUID());
        run(helper, "spreadplayers " + center.getX() + " " + center.getZ() + " 0 2 false " + kept.getStringUUID());

        helper.assertValueEqual(teleports(moved), List.of(TeleportCause.SPREAD_PLAYERS_COMMAND),
            "teleport hook calls");
        helper.assertTrue(TeleportCause.SPREAD_PLAYERS_COMMAND.isCommand(), "/spreadplayers counts as a command");
        helper.assertValueEqual(teleports(kept), List.of(TeleportCause.SPREAD_PLAYERS_COMMAND),
            "teleport hook calls (cancelled)");
        helper.assertValueEqual(kept.position(), keptBefore, "position after a cancelled /spreadplayers");
        moved.discard();
        kept.discard();
        helper.succeed();
    }

    // endregion

    // region Ender pearls

    private static void land(ThrownEnderpearl pearl, BlockPos on) {
        try {
            Method onHit = ThrownEnderpearl.class.getDeclaredMethod("onHit", HitResult.class);
            onHit.setAccessible(true);
            onHit.invoke(pearl, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false));
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Seeds the pearl's random so that its landing rolls an endermite: {@code onHit} first draws the particle
     * offsets (32 x nextDouble, nextGaussian, nextGaussian), then {@code nextFloat() < 0.05}.
     */
    private static void forceEndermiteRoll(ThrownEnderpearl pearl) {
        RandomSource random = pearl.getRandom();
        for (long seed = 0; ; seed++) {
            random.setSeed(seed);
            for (int i = 0; i < 32; i++) {
                random.nextDouble();
                random.nextGaussian();
                random.nextGaussian();
            }

            if (random.nextFloat() < 0.05F) {
                random.setSeed(seed);
                return;
            }
        }
    }

    private static List<Endermite> endermitesNear(GameTestHelper helper, Vec3 pos) {
        return helper.getLevel().getEntitiesOfClass(Endermite.class, new AABB(pos, pos).inflate(4));
    }

    @GameTest(maxTicks = 100)
    public void enderPearlFiresTheTeleportHookAndCancelsLikeNeoForge(GameTestHelper helper) {
        listen();
        floor(helper, 8);
        var level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
            BlockPos landingBlock = helper.absolutePos(new BlockPos(6, 0, 6));
            Vec3 landing = Vec3.atBottomCenterOf(landingBlock.above());
            boolean endermitesPossible = level.isSpawningMonsters()
                && level.getLevelData().getDifficulty() != Difficulty.PEACEFUL;
            LOGGER.info("Ender pearl teleport hook test: endermite control {}", endermitesPossible ? "on" : "off");

            // Not cancelled: the hook sees the pearl, the player lands (and, with the forced roll, an endermite spawns).
            player.teleportTo(start.x, start.y, start.z);
            ThrownEnderpearl pearl = new ThrownEnderpearl(level, player, new ItemStack(Items.ENDER_PEARL));
            pearl.snapTo(landing.x, landing.y, landing.z, 0, 0);
            pearl.setOldPosAndRot();
            forceEndermiteRoll(pearl);
            land(pearl, landingBlock);
            helper.assertValueEqual(teleports(player), List.of(TeleportCause.ENDER_PEARL), "teleport hook calls");
            helper.assertTrue(player.position().distanceTo(landing) < 0.01, "player at the landing spot");
            if (endermitesPossible) {
                helper.assertValueEqual(endermitesNear(helper, start).size(), 1, "endermites of the landed pearl");
            }

            endermitesNear(helper, start).forEach(Entity::discard);

            // Cancelled (as NeoForge's patch): no endermite roll, no teleport, no damage; the pearl is gone.
            CANCEL.add(player.getUUID());
            player.teleportTo(start.x, start.y, start.z);
            float health = player.getHealth();
            ThrownEnderpearl cancelled = new ThrownEnderpearl(level, player, new ItemStack(Items.ENDER_PEARL));
            cancelled.snapTo(landing.x, landing.y, landing.z, 0, 0);
            cancelled.setOldPosAndRot();
            forceEndermiteRoll(cancelled);
            land(cancelled, landingBlock);
            helper.assertValueEqual(teleports(player), List.of(TeleportCause.ENDER_PEARL, TeleportCause.ENDER_PEARL),
                "teleport hook calls");
            helper.assertTrue(player.position().distanceTo(start) < 0.01, "player stays after a cancelled pearl");
            helper.assertValueEqual(player.getHealth(), health, "health after a cancelled pearl");
            helper.assertValueEqual(endermitesNear(helper, start).size(), 0, "endermites of a cancelled pearl");
            helper.assertTrue(cancelled.isRemoved(), "the cancelled pearl is discarded");
        } finally {
            CANCEL.remove(player.getUUID());
            level.getServer().getPlayerList().remove(player);
        }

        helper.succeed();
    }

    // endregion
}
