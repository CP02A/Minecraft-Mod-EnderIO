package com.enderio.enderio.fabric.gametest;

import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIOItems;
import net.fabricmc.fabric.api.event.player.PlayerPickItemEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.Fluids;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.paint.block.entity.PaintedBlockEntity;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOChestLoot;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.platform.fabric.FabricEnderIOLoot;
import com.enderio.enderio.platform.fabric.FabricExtensions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The enderio Fabric glue that has no NeoForge counterpart test: painted block friction and sound (mixins), chest loot
 * injection, the position-aware block hooks (breaking a facade, light, pick block) and the teleport hook.
 */
public class FabricGlueGameTests {

    @GameTest
    public void paintedBlockUsesPaintFrictionAndSound(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        Block painted = EIOBlocks.PAINTED_STAIRS.get();
        ItemStack stack = new ItemStack(painted);
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.PACKED_ICE));

        BlockPos pos = helper.absolutePos(new BlockPos(1, 0, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
            stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));

        if (!(helper.getLevel().getBlockEntity(pos) instanceof PaintedBlockEntity paintedEntity)) {
            throw helper.assertionException("No painted block entity");
        }

        helper.assertValueEqual(paintedEntity.getPrimaryPaint().orElse(null), Blocks.PACKED_ICE, "paint");
        var state = helper.getLevel().getBlockState(pos);
        helper.assertValueEqual(FabricExtensions.friction(state, helper.getLevel(), pos, null),
            Blocks.PACKED_ICE.getFriction(), "friction of a packed-ice painted block");
        helper.assertValueEqual(FabricExtensions.soundType(state, helper.getLevel(), pos, null), SoundType.GLASS,
            "sound of a packed-ice painted block");
        helper.succeed();
    }

    @GameTest
    public void chestLootIsInjected(GameTestHelper helper) {
        ResourceKey<LootTable> mineshaft = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.withDefaultNamespace("chests/abandoned_mineshaft"));
        helper.assertValueEqual(FabricEnderIOLoot.injectionsFor(mineshaft), java.util.List.of(EIOChestLoot.COMMON_LOOT),
            "injections for chests/abandoned_mineshaft");

        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(EIOChestLoot.COMMON_LOOT.table());
        helper.assertTrue(table != LootTable.EMPTY, "enderio:chests/common_loot is loaded");
        helper.succeed();
    }

    @GameTest
    public void teleportHookPassesTargetWithoutObelisk(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 target = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 1, 3)));
        helper.assertValueEqual(Services.EVENTS.fireEntityTeleport(player, helper.getLevel(), target), target,
            "teleport target without an inhibitor obelisk");
        helper.succeed();
    }

    // region Position-aware hooks (FabricExtensions and its mixins)

    @GameTest(maxTicks = 40)
    public void breakingAFacadeKeepsTheConduit(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.placeConduit(helper.getConduit(EIOConduits.ENERGY), 1, 1, 1);
        ItemStack facade = new ItemStack(EIOItems.CONDUIT_FACADE.get());
        facade.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.STONE));
        helper.getConduitBundle(1, 1, 1).setFacadeProvider(facade);

        // ServerPlayerGameModeMixin: the bundle's onDestroyedByPlayer removes the facade and keeps the block.
        ServerPlayer player = vanilla.makeMockServerPlayerInLevel();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(1, 1, 1);
        vanilla.assertTrue(player.gameMode.destroyBlock(pos), "the break is handled");

        var bundle = helper.getConduitBundle(1, 1, 1);
        vanilla.assertFalse(bundle.hasFacade(), "the facade is removed");
        vanilla.assertValueEqual(bundle.getConduits().size(), 1, "conduits left in the bundle");
        vanilla.succeed();
    }

    @GameTest(maxTicks = 60)
    public void fluidTankLightReachesTheLightEngine(GameTestHelper vanilla) {
        EnderTestHelper helper = new EnderTestHelper(vanilla);
        helper.setBlock(1, 1, 1, EIOBlocks.FLUID_TANK.get());
        BlockPos pos = helper.absolutePos(1, 1, 1);
        vanilla.startSequence()
            .thenExecute(() -> {
                var tank = Services.TRANSFER.findFluids(helper.getLevel(), pos, null);
                vanilla.assertTrue(tank != null, "the tank exposes fluids");
                tank.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
            })
            .thenExecuteAfter(10, () -> {
                var state = helper.getLevel().getBlockState(pos);
                vanilla.assertValueEqual(FabricExtensions.lightEmission(state, helper.getLevel(), pos), 15,
                    "light emission of a lava tank");
                vanilla.assertTrue(helper.getLevel().getBrightness(LightLayer.BLOCK, pos.above()) >= 13,
                    "block light above a lava tank (BlockLightEngineMixin)");
            })
            .thenSucceed();
    }

    @GameTest
    public void pickBlockOnAPaintedBlockKeepsThePaint(GameTestHelper vanilla) {
        BlockPos pos = vanilla.absolutePos(new BlockPos(1, 0, 1));
        var player = vanilla.makeMockServerPlayerInLevel();
        ItemStack stack = new ItemStack(EIOBlocks.PAINTED_FENCE.get());
        stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(Blocks.OAK_PLANKS));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(vanilla.getLevel(), player, InteractionHand.MAIN_HAND,
            stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));

        var state = vanilla.getLevel().getBlockState(pos);
        ItemStack picked = PlayerPickItemEvents.BLOCK.invoker().onPickItemFromBlock(player, pos, state, false);
        vanilla.assertTrue(picked != null && picked.is(EIOBlocks.PAINTED_FENCE.get().asItem()), "picked " + picked);
        vanilla.assertValueEqual(picked.get(EIODataComponents.BLOCK_PAINT), BlockPaintData.of(Blocks.OAK_PLANKS),
            "paint of the picked item");
        vanilla.succeed();
    }

    // endregion

    // region Vanilla teleports reach the teleport hook (endercore-fabric teleport mixins)

    private static final Map<UUID, FabricPlatformEvents.TeleportCause> LAST_TELEPORT = new ConcurrentHashMap<>();
    private static boolean listening;

    private static synchronized void listenToTeleports() {
        if (!listening) {
            listening = true;
            FabricPlatformEvents.ENTITY_TELEPORT.register((entity, level, target, cause) -> {
                LAST_TELEPORT.put(entity.getUUID(), cause);
                return target;
            });
        }
    }

    @GameTest
    public void randomTeleportFiresTheTeleportHook(GameTestHelper helper) {
        listenToTeleports();
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.STONE);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        boolean teleported = pig.randomTeleport(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, false,
            BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO);
        helper.assertTrue(teleported, "the pig teleported");
        helper.assertValueEqual(LAST_TELEPORT.get(pig.getUUID()), FabricPlatformEvents.TeleportCause.RANDOM,
            "teleport cause");
        helper.succeed();
    }

    @GameTest
    public void teleportCommandFiresTheTeleportHook(GameTestHelper helper) {
        listenToTeleports();
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput()
                .withLevel(helper.getLevel()),
            "tp " + pig.getStringUUID() + " " + target.getX() + " " + target.getY() + " " + target.getZ());
        helper.assertValueEqual(LAST_TELEPORT.get(pig.getUUID()), FabricPlatformEvents.TeleportCause.COMMAND,
            "teleport cause");
        helper.succeed();
    }

    // endregion
}
