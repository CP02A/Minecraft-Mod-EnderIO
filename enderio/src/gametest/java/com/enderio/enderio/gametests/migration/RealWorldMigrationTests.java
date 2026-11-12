package com.enderio.enderio.gametests.migration;

import com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters;
import com.enderio.core.common.util.EntityNBT;
import com.enderio.core.common.util.LegacyDataFixer;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.io.IOMode;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.conduits.network.ConduitNetworkSavedData;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.fluid.FluidConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.item.ItemConduit;
import com.enderio.enderio.content.conduits.type.item.ItemConduitConnectionConfig;
import com.enderio.enderio.content.dev_tools.CreativePowerBlockEntity;
import com.enderio.enderio.content.filters.item.general.EnderItemFilter;
import com.enderio.enderio.content.machines.alloy.AlloySmelterBlockEntity;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlockEntity;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankSavedData;
import com.enderio.enderio.content.machines.sag_mill.SagMillBlockEntity;
import com.enderio.enderio.content.paint.block.entity.DoublePaintedBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.content.travel.travel_anchor.AnchorTravelTarget;
import com.enderio.enderio.content.travel.travel_anchor.PaintedTravelAnchorBlockEntity;
import com.enderio.enderio.content.travel.travel_anchor.TravelAnchorBlockEntity;
import com.enderio.enderio.foundation.MachineNBTKeys;
import com.enderio.enderio.foundation.migration.LegacySavedDataMigration;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Loads a world that Ender IO saved on Minecraft 1.21.1 and checks that its content survives the upgrade.
 * <p>
 * The data in {@code src/gametest/resources/enderio_tests/legacy_1_21_1/world} was not written by hand: a throwaway game
 * test on the {@code 1.21.1} branch built a scene at {@link #ORIGIN} (machines, conduits, capacitor banks, travel
 * anchors, painted blocks, a chest with a soul vial and a filter) and saved the world. The test keeps the saved data
 * files at their 1.21.1 paths and the two chunks of the scene, cut out of the region file unchanged. The same scene was
 * also saved as a structure template ({@code data/enderio_test/structure/legacy_1_21_1_scene.nbt}).
 * <p>
 * {@link #legacyWorldLoads} goes through the same steps as opening the old world: the saved data files are moved and
 * read by vanilla's saved data storage, and the chunks are handed to the level's chunk storage and loaded by vanilla
 * (chunk DataFixer, then block entity loading).
 */
@ForEachTest(groups = "migration")
public class RealWorldMigrationTests {

    private static final String WORLD = "/enderio_tests/legacy_1_21_1/world/";

    /**
     * Where the scene was built in the 1.21.1 world (chunks 62,62 and 63,62).
     */
    private static final BlockPos ORIGIN = new BlockPos(1000, 100, 1000);
    private static final BlockPos SIZE = new BlockPos(16, 3, 8);
    private static final List<ChunkPos> CHUNKS = List.of(new ChunkPos(62, 62), new ChunkPos(63, 62));

    private static final List<String> SAVED_DATA_FILES = List.of(
        "data/enderio_capacitor_bank_network.dat", "data/enderio_conduit_network.dat", "data/enderio_traveldata.dat",
        "DIM-1/data/enderio_capacitor_bank_network.dat", "DIM-1/data/enderio_conduit_network.dat",
        "DIM1/data/enderio_capacitor_bank_network.dat", "DIM1/data/enderio_conduit_network.dat");

    // Scene layout (relative to the origin), see the class comment.
    private static final BlockPos SOURCE_CHEST = new BlockPos(0, 1, 0);
    private static final BlockPos TARGET_CHEST = new BlockPos(2, 1, 0);
    private static final BlockPos SOURCE_TANK = new BlockPos(0, 1, 2);
    private static final BlockPos TARGET_TANK = new BlockPos(2, 1, 2);
    private static final BlockPos SOURCE_BANK = new BlockPos(0, 0, 1);
    private static final BlockPos SAG_MILL = new BlockPos(2, 0, 1);
    private static final BlockPos BUNDLE_0 = new BlockPos(0, 1, 1);
    private static final BlockPos BUNDLE_1 = new BlockPos(1, 1, 1);
    private static final BlockPos BUNDLE_2 = new BlockPos(2, 1, 1);
    private static final BlockPos REDSTONE = new BlockPos(0, 2, 1);
    private static final BlockPos MULTIBLOCK_BANK = new BlockPos(5, 0, 0);
    private static final BlockPos ALLOY_SMELTER = new BlockPos(5, 0, 4);
    private static final BlockPos HOME_ANCHOR = new BlockPos(8, 0, 0);
    private static final BlockPos BASE_ANCHOR = new BlockPos(8, 0, 3);
    private static final BlockPos PAINTED_ANCHOR = new BlockPos(8, 0, 6);
    private static final BlockPos PAINTED_FENCE = new BlockPos(10, 0, 0);
    private static final BlockPos PAINTED_STAIRS = new BlockPos(10, 0, 2);
    private static final BlockPos PAINTED_SLAB = new BlockPos(10, 0, 4);
    private static final BlockPos SOUL_CHEST = new BlockPos(12, 0, 0);
    private static final BlockPos CREATIVE_POWER = new BlockPos(14, 0, 0);

    @GameTest(timeoutTicks = 600)
    @TestHolder(description = "A real 1.21.1 world (saved data files and chunks) upgrades: block entities, networks, travel targets and transfers.")
    public static void legacyWorldLoads(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));
        test.onGameTest(EnderGameTestHelper.class, helper -> {
            ServerLevel level = helper.getLevel();
            Function<BlockPos, BlockPos> at = ORIGIN::offset;
            int[] pushed = new int[1];

            helper.startSequence()
                .thenExecute(() -> loadLegacyWorld(helper))
                .thenIdle(5)
                .thenExecute(() -> {
                    assertBlockEntities(helper, at, true);
                    assertWorldOnlyData(helper, at);
                    assertChunkVersionStamp(helper, at);
                })
                // The extracting connections need a redstone signal (active_with_signal); give them one.
                .thenExecute(() -> level.setBlockAndUpdate(at.apply(REDSTONE), Blocks.REDSTONE_BLOCK.defaultBlockState()))
                // Energy conduits do not pull, sources push, and capacitor banks never push upwards (also on 1.21.1),
                // so the bank under bundle 0 cannot feed it. Push energy into the conduit there instead: the network must
                // hand it to the SAG mill at the other end.
                .thenIdle(5)
                .thenExecute(() -> {
                    var conduitEnergy = NeoForgeTransferAdapters.wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, at.apply(BUNDLE_0), Direction.DOWN));
                    helper.assertTrue(conduitEnergy != null, "energy conduit exposes energy");
                    pushed[0] = conduitEnergy.receiveEnergy(1_000, false);
                })
                .thenIdle(100)
                .thenExecute(() -> assertTransfers(helper, at, pushed[0]))
                .thenExecute(() -> clearScene(level))
                .thenSucceed();
        });
    }

    @GameTest(template = "enderio_test:legacy_1_21_1_scene", timeoutTicks = 300)
    @TestHolder(description = "A structure template saved on 1.21.1 with Ender IO block entities places with all their data.")
    public static void legacyStructureLoads(final EnderGameTestHelper helper) {
        // The template holds block entity data only: travel anchor names and capacitor bank energy live in saved data
        // and are not part of a structure (as on 1.21.1).
        // Conduit bundles get their data after they are placed (structure templates, schematics); they must still
        // build their network nodes and form networks that move items, fluids and energy.
        ServerLevel level = helper.getLevel();
        Function<BlockPos, BlockPos> at = pos -> helper.absolutePos(pos.above());
        int[] pushed = new int[1];
        helper.startSequence()
            .thenIdle(5)
            .thenExecute(() -> assertBlockEntities(helper, at, true))
            .thenExecute(() -> level.setBlockAndUpdate(at.apply(REDSTONE), Blocks.REDSTONE_BLOCK.defaultBlockState()))
            .thenIdle(5)
            .thenExecute(() -> {
                var conduitEnergy = NeoForgeTransferAdapters.wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, at.apply(BUNDLE_0), Direction.DOWN));
                helper.assertTrue(conduitEnergy != null, "energy conduit exposes energy");
                pushed[0] = conduitEnergy.receiveEnergy(1_000, false);
            })
            .thenIdle(100)
            .thenExecute(() -> {
                assertItemsMoved(helper, at);
                assertFluidMoved(helper, at);
                helper.assertTrue(pushed[0] > 0, "energy conduit accepted energy (" + pushed[0] + ")");
                helper.assertValueEqual(energy(level, at.apply(SAG_MILL)), pushed[0], "energy delivered to the SAG mill");
            })
            .thenSucceed();
    }

    // region Loading

    private static void loadLegacyWorld(EnderGameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Path world = tempDir();
        try {
            // 1. Saved data: move the files like on server start, then read them with vanilla's saved data storage.
            for (String file : SAVED_DATA_FILES) {
                Path target = world.resolve(file);
                Files.createDirectories(target.getParent());
                try (InputStream in = resource(file)) {
                    Files.copy(in, target);
                }
            }

            int moved = LegacySavedDataMigration.migrate(world);
            helper.assertValueEqual(moved, SAVED_DATA_FILES.size(), "migrated saved data files");
            helper.assertTrue(Files.isRegularFile(world.resolve("dimensions/minecraft/the_nether/data/enderio/conduit_network.dat")),
                "nether conduit networks moved");
            helper.assertTrue(Files.isRegularFile(world.resolve("dimensions/minecraft/the_end/data/enderio/capacitor_bank_network.dat")),
                "end capacitor bank networks moved");

            var storage = new SavedDataStorage(level, world.resolve("dimensions/minecraft/overworld/data"),
                level.getServer().getFixerUpper(), level.registryAccess());
            var travelData = Objects.requireNonNull(storage.get(TravelTargetSavedData.TYPE), "travel data loads");
            var bankData = Objects.requireNonNull(storage.get(CapacitorBankSavedData.TYPE), "capacitor bank data loads");
            var conduitData = Objects.requireNonNull(storage.get(ConduitNetworkSavedData.TYPE), "conduit network data loads");

            assertTravelTargets(helper, travelData);
            assertConduitNetworkData(helper, level, conduitData);

            // Hand the data to the running level, as if it had been loaded with it. Only the scene's networks: the
            // 1.21.1 file also has networks of the game tests that ran in that world.
            var liveTravel = TravelTargetSavedData.getTravelData(level);
            travelData.getTravelTargets().forEach(target -> liveTravel.setTravelTarget(level, target));
            mergeCapacitorBanks(bankData, CapacitorBankSavedData.get(level));

            // 2. Chunks: put the 1.21.1 chunk NBT into the level's chunk storage and let vanilla load it.
            for (ChunkPos chunk : CHUNKS) {
                CompoundTag tag;
                try (InputStream in = resource("region/chunk_" + chunk.x() + "_" + chunk.z() + ".nbt")) {
                    tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                }
                helper.assertValueEqual(NbtUtils.getDataVersion(tag, 0), LegacyDataFixer.MC_1_21_1, "chunk data version");
                helper.assertFalse(level.hasChunk(chunk.x(), chunk.z()), "scene chunk is not loaded yet");
                level.getChunkSource().chunkMap.write(chunk, tag).join();
            }

            for (ChunkPos chunk : CHUNKS) {
                level.setChunkForced(chunk.x(), chunk.z(), true);
                level.getChunk(chunk.x(), chunk.z());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteRecursively(world);
        }
    }

    private static void mergeCapacitorBanks(CapacitorBankSavedData from, CapacitorBankSavedData into) {
        try {
            Field networksField = CapacitorBankSavedData.class.getDeclaredField("networks");
            Field nodesField = CapacitorBankSavedData.class.getDeclaredField("unclaimedNodes");
            networksField.setAccessible(true);
            nodesField.setAccessible(true);

            @SuppressWarnings("unchecked")
            Set<Object> fromNetworks = (Set<Object>) networksField.get(from);
            @SuppressWarnings("unchecked")
            Map<BlockPos, Object> fromNodes = (Map<BlockPos, Object>) nodesField.get(from);
            @SuppressWarnings("unchecked")
            Set<Object> intoNetworks = (Set<Object>) networksField.get(into);
            @SuppressWarnings("unchecked")
            Map<BlockPos, Object> intoNodes = (Map<BlockPos, Object>) nodesField.get(into);

            for (var network : fromNetworks) {
                var positions = ((com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankNetwork) network).positions();
                if (positions.stream().allMatch(RealWorldMigrationTests::inScene)) {
                    intoNetworks.add(network);
                    positions.forEach(pos -> intoNodes.put(pos, fromNodes.get(pos)));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean inScene(BlockPos pos) {
        return pos.getX() >= ORIGIN.getX() && pos.getX() < ORIGIN.getX() + SIZE.getX()
            && pos.getY() >= ORIGIN.getY() && pos.getY() < ORIGIN.getY() + SIZE.getY()
            && pos.getZ() >= ORIGIN.getZ() && pos.getZ() < ORIGIN.getZ() + SIZE.getZ();
    }

    private static void clearScene(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(ORIGIN, ORIGIN.offset(SIZE))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (ChunkPos chunk : CHUNKS) {
            level.setChunkForced(chunk.x(), chunk.z(), false);
        }
    }

    // endregion

    // region Saved data checks

    private static void assertTravelTargets(EnderGameTestHelper helper, TravelTargetSavedData data) {
        var home = (AnchorTravelTarget) data.getTravelTarget(ORIGIN.offset(HOME_ANCHOR)).orElseThrow();
        helper.assertValueEqual(home.name(), "Home", "home anchor name");
        // minecraft:chain was renamed to minecraft:iron_chain after 1.21.1.
        helper.assertValueEqual(home.icon(), Items.IRON_CHAIN, "home anchor icon");
        helper.assertTrue(home.isVisible(), "home anchor visible");

        var base = (AnchorTravelTarget) data.getTravelTarget(ORIGIN.offset(BASE_ANCHOR)).orElseThrow();
        helper.assertValueEqual(base.name(), "Base", "base anchor name");
        helper.assertValueEqual(base.icon(), Items.DIAMOND, "base anchor icon");
        helper.assertFalse(base.isVisible(), "base anchor hidden");

        var painted = (AnchorTravelTarget) data.getTravelTarget(ORIGIN.offset(PAINTED_ANCHOR)).orElseThrow();
        helper.assertValueEqual(painted.name(), "Painted", "painted anchor name");
    }

    private static void assertConduitNetworkData(EnderGameTestHelper helper, ServerLevel level, ConduitNetworkSavedData data) {
        // Every conduit of the three bundles has its node in the moved file (claimNode hands it out exactly once).
        for (var key : List.of(EIOConduits.ITEM, EIOConduits.FLUID, EIOConduits.ENERGY)) {
            var conduit = conduit(level, key);
            for (BlockPos bundle : List.of(BUNDLE_0, BUNDLE_1, BUNDLE_2)) {
                var node = data.claimNode(conduit, ORIGIN.offset(bundle));
                helper.assertTrue(node != null, "saved " + key.identifier() + " node at " + bundle);
            }
        }
    }

    // endregion

    // region Block entity checks (world and structure)

    private static void assertBlockEntities(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at, boolean checkNetworks) {
        ServerLevel level = helper.getLevel();

        // Machine: inventory (names, enchantments, damage, renamed items), IO config, redstone control, energy.
        var smelter = blockEntity(helper, at, ALLOY_SMELTER, AlloySmelterBlockEntity.class);
        helper.assertValueEqual(smelter.getRedstoneControl(), RedstoneControl.NEVER_ACTIVE, "alloy smelter redstone control");
        helper.assertValueEqual(smelter.getIOMode(Direction.UP), IOMode.PULL, "alloy smelter IO up");
        helper.assertValueEqual(smelter.getIOMode(Direction.EAST), IOMode.PUSH, "alloy smelter IO east");
        helper.assertValueEqual(smelter.getIOMode(Direction.WEST), IOMode.DISABLED, "alloy smelter IO west");
        helper.assertValueEqual(smelter.getIOMode(Direction.NORTH), IOMode.NONE, "alloy smelter IO north");
        helper.assertValueEqual(smelter.getEnergyStorage().getEnergyStored(), 12_345, "alloy smelter energy");

        var inventory = smelter.getInventory();
        var ingots = inventory.getStackInSlot(0);
        assertStack(helper, ingots, Items.IRON_INGOT, 7, "Legacy Iron", "smelter slot 0");
        assertBook(helper, level, inventory.getStackInSlot(1), "Old Tome", "smelter slot 1");
        assertStack(helper, inventory.getStackInSlot(2), Items.IRON_CHAIN, 3, null, "smelter slot 2 (renamed item)");
        assertSword(helper, level, inventory.getStackInSlot(3), "smelter slot 3");
        assertStack(helper, inventory.getStackInSlot(4), EIOItems.DOUBLE_LAYER_CAPACITOR.get(), 1, null, "smelter capacitor");

        var sag = blockEntity(helper, at, SAG_MILL, SagMillBlockEntity.class);
        assertStack(helper, sag.getInventory().getStackInSlot(sag.getInventory().layout().getCapacitorSlot()),
            EIOItems.BASIC_CAPACITOR.get(), 1, null, "sag mill capacitor");

        // Legacy machine: the redstone control attachment was a bare string on 1.21.1.
        var creative = blockEntity(helper, at, CREATIVE_POWER, CreativePowerBlockEntity.class);
        helper.assertValueEqual(creative.getRedstoneControl(), RedstoneControl.ACTIVE_WITH_SIGNAL, "creative power redstone control");

        // Capacitor bank IO config (block entity data).
        var bank = blockEntity(helper, at, MULTIBLOCK_BANK, CapacitorBankBlockEntity.class);
        helper.assertValueEqual(bank.getIOMode(Direction.NORTH), IOMode.PUSH, "capacitor bank IO north");

        // Painted blocks, including a paint block that was renamed after 1.21.1.
        assertPaint(helper, blockEntity(helper, at, PAINTED_FENCE, SinglePaintedBlockEntity.class).getPrimaryPaint().orElse(null),
            Blocks.BIRCH_PLANKS, "painted fence");
        assertPaint(helper, blockEntity(helper, at, PAINTED_STAIRS, SinglePaintedBlockEntity.class).getPrimaryPaint().orElse(null),
            Blocks.IRON_CHAIN, "painted stairs (renamed block)");
        var slab = blockEntity(helper, at, PAINTED_SLAB, DoublePaintedBlockEntity.class);
        assertPaint(helper, slab.getPrimaryPaint().orElse(null), Blocks.STONE, "painted slab primary");
        assertPaint(helper, slab.getSecondaryPaint().orElse(null), Blocks.GOLD_BLOCK, "painted slab secondary");
        assertPaint(helper, blockEntity(helper, at, PAINTED_ANCHOR, PaintedTravelAnchorBlockEntity.class).getPrimaryPaint().orElse(null),
            Blocks.STONE_BRICKS, "painted travel anchor");

        // Vanilla chest: soul vial, configured filter, enchanted named sword.
        var chest = (Container) blockEntity(helper, at, SOUL_CHEST, BlockEntity.class);
        assertSoulVial(helper, level, chest.getItem(0));
        assertStack(helper, chest.getItem(1), EIOItems.SOUL_VIAL.get(), 2, null, "empty soul vials");
        assertChestFilter(helper, level, chest.getItem(2));
        assertSword(helper, level, chest.getItem(3), "chest slot 3");

        // Conduits.
        assertConduits(helper, at, checkNetworks);
    }

    private static void assertConduits(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at, boolean checkNetworks) {
        ServerLevel level = helper.getLevel();
        var item = conduit(level, EIOConduits.ITEM);
        var fluid = conduit(level, EIOConduits.FLUID);
        var energy = conduit(level, EIOConduits.ENERGY);

        var bundles = List.of(blockEntity(helper, at, BUNDLE_0, ConduitBundleBlockEntity.class),
            blockEntity(helper, at, BUNDLE_1, ConduitBundleBlockEntity.class), blockEntity(helper, at, BUNDLE_2, ConduitBundleBlockEntity.class));
        for (var bundle : bundles) {
            helper.assertValueEqual(bundle.getConduits().size(), 3, "conduits in bundle at " + helper.relativePos(bundle.getBlockPos()));
        }

        // Networks re-formed: one network per conduit type over all three bundles.
        for (var conduit : checkNetworks ? List.of(item, fluid, energy) : List.<Holder<Conduit<?, ?>>>of()) {
            var first = bundles.get(0).getConduitNode(conduit);
            helper.assertTrue(first != null && first.getNetwork() != null, conduit.getRegisteredName() + " network formed");
            for (var bundle : bundles) {
                var node = bundle.getConduitNode(conduit);
                helper.assertTrue(node != null && node.getNetwork() == first.getNetwork(),
                    conduit.getRegisteredName() + " network shared by all bundles");
            }
        }

        // Facade.
        helper.assertTrue(bundles.get(1).hasFacade(), "facade kept");
        helper.assertValueEqual(bundles.get(1).getFacadeBlock(), Blocks.OAK_PLANKS, "facade block");

        // Connection configs.
        var itemExtract = (ItemConduitConnectionConfig) bundles.get(0).getConnectionConfig(item, Direction.NORTH);
        helper.assertTrue(itemExtract.isExtract() && !itemExtract.isInsert(), "item extract connection");
        helper.assertValueEqual(itemExtract.extractRedstoneControl(), RedstoneControl.ACTIVE_WITH_SIGNAL, "item extract redstone control");
        var itemInsert = (ItemConduitConnectionConfig) bundles.get(2).getConnectionConfig(item, Direction.NORTH);
        helper.assertTrue(itemInsert.isInsert() && !itemInsert.isExtract(), "item insert connection");
        var fluidExtract = (FluidConduitConnectionConfig) bundles.get(0).getConnectionConfig(fluid, Direction.SOUTH);
        helper.assertTrue(fluidExtract.isExtract() && !fluidExtract.isInsert(), "fluid extract connection");
        helper.assertValueEqual(fluidExtract.extractRedstoneControl(), RedstoneControl.ACTIVE_WITH_SIGNAL, "fluid extract redstone control");
        var energyExtract = (EnergyConduitConnectionConfig) bundles.get(0).getConnectionConfig(energy, Direction.DOWN);
        helper.assertTrue(energyExtract.isExtract() && !energyExtract.isInsert(), "energy extract connection");
        helper.assertValueEqual(energyExtract.extractRedstoneControl(), RedstoneControl.ACTIVE_WITH_SIGNAL, "energy extract redstone control");

        // Filters in the connection inventories.
        var extractFilter = bundles.get(0).getConnectionInventory(item, Direction.NORTH).getStackInSlot(ItemConduit.EXTRACT_FILTER_SLOT);
        helper.assertValueEqual(extractFilter.getItem(), EIOItems.BASIC_ITEM_FILTER.get(), "extract filter item");
        var extractConfig = Objects.requireNonNull(extractFilter.get(EIODataComponents.ITEM_FILTER), "extract filter config");
        helper.assertValueEqual(extractConfig.matches().get(0).getItem(), Items.DIAMOND, "extract filter entry");

        var insertFilter = bundles.get(2).getConnectionInventory(item, Direction.NORTH).getStackInSlot(ItemConduit.INSERT_FILTER_SLOT);
        helper.assertValueEqual(insertFilter.getItem(), EIOItems.ADVANCED_ITEM_FILTER.get(), "insert filter item");
        var insertConfig = Objects.requireNonNull(insertFilter.get(EIODataComponents.ITEM_FILTER), "insert filter config");
        helper.assertValueEqual(insertConfig.matches().get(0).getItem(), Items.DIAMOND, "insert filter entry 0");
        assertBook(helper, level, insertConfig.matches().get(1), "Filter Book", "insert filter entry 1");
    }

    private static void assertWorldOnlyData(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at) {
        ServerLevel level = helper.getLevel();

        // Capacitor banks: energy and redstone control come from the network saved data.
        var bank = blockEntity(helper, at, MULTIBLOCK_BANK, CapacitorBankBlockEntity.class);
        helper.assertValueEqual(bank.getNetwork().positions().size(), 4, "multiblock size");
        helper.assertValueEqual(bank.getNetwork().getTotalEnergyStored(), 1_500_000L, "multiblock energy");
        helper.assertValueEqual(bank.getRedstoneControl(), RedstoneControl.ACTIVE_WITHOUT_SIGNAL, "multiblock redstone control");
        helper.assertValueEqual(energy(level, at.apply(SOURCE_BANK)), 300_000, "single bank energy");

        // Travel anchors read their target from the saved data.
        var home = blockEntity(helper, at, HOME_ANCHOR, TravelAnchorBlockEntity.class);
        helper.assertValueEqual(home.getName(), "Home", "home anchor name");
        helper.assertValueEqual(home.getIcon(), Items.IRON_CHAIN, "home anchor icon");
        var base = blockEntity(helper, at, BASE_ANCHOR, TravelAnchorBlockEntity.class);
        helper.assertValueEqual(base.getName(), "Base", "base anchor name");
        helper.assertFalse(base.isVisible(), "base anchor hidden");
        helper.assertValueEqual(blockEntity(helper, at, PAINTED_ANCHOR, TravelAnchorBlockEntity.class).getName(), "Painted",
            "painted anchor name");
    }

    private static void assertChunkVersionStamp(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at) {
        // Saving again writes the new format with the version stamp, so nothing is upgraded twice.
        var smelter = blockEntity(helper, at, ALLOY_SMELTER, AlloySmelterBlockEntity.class);
        CompoundTag saved = smelter.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertValueEqual(saved.getIntOr(LegacyDataFixer.DATA_VERSION_KEY, 0), LegacyDataFixer.currentVersion(), "data version stamp");
        helper.assertTrue(saved.contains(MachineNBTKeys.REDSTONE_CONTROL), "redstone control saved");
    }

    private static void assertTransfers(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at, int pushedEnergy) {
        ServerLevel level = helper.getLevel();
        assertItemsMoved(helper, at);
        assertFluidMoved(helper, at);

        helper.assertTrue(pushedEnergy > 0, "energy conduit accepted energy (" + pushedEnergy + ")");
        helper.assertValueEqual(energy(level, at.apply(SAG_MILL)), pushedEnergy, "energy delivered to the SAG mill");
        helper.assertValueEqual(energy(level, at.apply(SOURCE_BANK)), 300_000, "single bank energy (not a sink: insert is off)");
    }

    private static void assertItemsMoved(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at) {
        // Only diamonds pass the extract filter.
        var source = (Container) helper.getLevel().getBlockEntity(at.apply(SOURCE_CHEST));
        var target = (Container) helper.getLevel().getBlockEntity(at.apply(TARGET_CHEST));
        helper.assertValueEqual(count(source, Items.DIAMOND), 0, "diamonds left in the source chest");
        helper.assertValueEqual(count(source, Items.DIRT), 4, "dirt left in the source chest (filtered)");
        helper.assertValueEqual(count(target, Items.DIAMOND), 8, "diamonds in the target chest");
    }

    private static void assertFluidMoved(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at) {
        int source = fluid(helper.getLevel(), at.apply(SOURCE_TANK));
        int target = fluid(helper.getLevel(), at.apply(TARGET_TANK));
        helper.assertTrue(target > 0, "fluid conduit filled the target tank (has " + target + " mB)");
        helper.assertValueEqual(source + target, 8_000, "water in both tanks");
    }

    // endregion

    // region Stack checks

    private static void assertStack(EnderGameTestHelper helper, ItemStack stack, Item item, int count, String name, String what) {
        helper.assertValueEqual(stack.getItem(), item, what + " item");
        helper.assertValueEqual(stack.getCount(), count, what + " count");
        if (name != null) {
            helper.assertValueEqual(stack.getHoverName().getString(), name, what + " name (was a JSON string)");
        }
    }

    private static void assertBook(EnderGameTestHelper helper, ServerLevel level, ItemStack book, String name, String what) {
        assertStack(helper, book, Items.ENCHANTED_BOOK, 1, name, what);
        helper.assertValueEqual(level(book.get(DataComponents.STORED_ENCHANTMENTS), level, Enchantments.SHARPNESS), 3,
            what + " stored sharpness");
    }

    private static void assertSword(EnderGameTestHelper helper, ServerLevel level, ItemStack sword, String what) {
        assertStack(helper, sword, Items.DIAMOND_SWORD, 1, "Excalibur", what);
        helper.assertValueEqual(level(sword.get(DataComponents.ENCHANTMENTS), level, Enchantments.SHARPNESS), 5, what + " sharpness");
        helper.assertValueEqual(level(sword.get(DataComponents.ENCHANTMENTS), level, Enchantments.UNBREAKING), 3, what + " unbreaking");
        helper.assertValueEqual(sword.getDamageValue(), 10, what + " damage");
    }

    private static void assertSoulVial(EnderGameTestHelper helper, ServerLevel level, ItemStack vial) {
        helper.assertValueEqual(vial.getItem(), EIOItems.SOUL_VIAL.get(), "soul vial");
        var soul = Objects.requireNonNull(vial.get(EIODataComponents.SOUL), "soul component");
        helper.assertValueEqual(soul.entityType(), EntityTypes.WOLF, "soul entity type");

        var entity = EntityNBT.create(soul.getEntityTagWithId(), level, EntitySpawnReason.LOAD).orElse(null);
        helper.assertTrue(entity instanceof LivingEntity, "soul entity loads");
        helper.assertValueEqual(entity.getCustomName() == null ? null : entity.getCustomName().getString(), "Rex", "soul entity name");
        helper.assertValueEqual(((LivingEntity) entity).getHealth(), 5.0f, "soul entity health");
    }

    private static void assertChestFilter(EnderGameTestHelper helper, ServerLevel level, ItemStack filterItem) {
        helper.assertValueEqual(filterItem.getItem(), EIOItems.BASIC_ITEM_FILTER.get(), "filter item");
        EnderItemFilter filter = Objects.requireNonNull(filterItem.get(EIODataComponents.ITEM_FILTER), "filter config");
        helper.assertTrue(filter.isDenyList(), "filter deny list");
        helper.assertTrue(filter.shouldCompareComponents(), "filter compares components");
        assertStack(helper, filter.matches().get(0), Items.IRON_CHAIN, 2, null, "filter entry 0 (renamed item)");
        assertBook(helper, level, filter.matches().get(1), "Filter Book", "filter entry 1");
        helper.assertTrue(filter.matches().get(2).isEmpty(), "filter entry 2 empty");
        assertStack(helper, filter.matches().get(3), Items.COBBLESTONE, 1, null, "filter entry 3");
    }

    private static void assertPaint(EnderGameTestHelper helper, Block actual, Block expected, String what) {
        helper.assertValueEqual(actual, expected, what + " paint");
    }

    private static int level(ItemEnchantments enchantments, ServerLevel level, ResourceKey<Enchantment> key) {
        if (enchantments == null) {
            return 0;
        }
        return enchantments.getLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key));
    }

    // endregion

    // region Helpers

    private static <T> T blockEntity(EnderGameTestHelper helper, Function<BlockPos, BlockPos> at, BlockPos pos, Class<T> type) {
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(at.apply(pos));
        helper.assertTrue(type.isInstance(blockEntity), "expected " + type.getSimpleName() + " at scene " + pos.toShortString()
            + ", found " + (blockEntity == null ? "nothing" : blockEntity.getClass().getSimpleName()));
        return type.cast(blockEntity);
    }

    private static Holder<Conduit<?, ?>> conduit(ServerLevel level, ResourceKey<Conduit<?, ?>> key) {
        return level.registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(key);
    }

    private static int energy(ServerLevel level, BlockPos pos) {
        var storage = NeoForgeTransferAdapters.wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, null));
        return storage == null ? -1 : storage.getEnergyStored();
    }

    private static int fluid(ServerLevel level, BlockPos pos) {
        var handler = NeoForgeTransferAdapters.wrapFluids(level.getCapability(Capabilities.Fluid.BLOCK, pos, null));
        return handler == null ? -1 : handler.drain(new FluidStack(Fluids.WATER, Integer.MAX_VALUE),
            com.enderio.core.common.transfer.IFluidHandler.FluidAction.SIMULATE).getAmount();
    }

    private static int count(Container container, Item item) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                count += container.getItem(i).getCount();
            }
        }
        return count;
    }

    private static InputStream resource(String path) {
        return Objects.requireNonNull(RealWorldMigrationTests.class.getResourceAsStream(WORLD + path), "missing test resource " + path);
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("enderio_real_world_migration");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteRecursively(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
        }
    }

    // endregion
}
