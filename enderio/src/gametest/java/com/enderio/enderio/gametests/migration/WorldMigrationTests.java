package com.enderio.enderio.gametests.migration;

import com.enderio.core.common.util.LegacyDataFixer;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.dev_tools.CreativePowerBlockEntity;
import com.enderio.enderio.content.filters.item.general.EnderItemFilter;
import com.enderio.enderio.content.machines.alloy.AlloySmelterBlockEntity;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.content.travel.travel_anchor.AnchorTravelTarget;
import com.enderio.enderio.foundation.MachineNBTKeys;
import com.enderio.enderio.foundation.migration.LegacySavedDataMigration;
import com.enderio.enderio.gametests.util.EnderGameTestHelper;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Loads data in the format Ender IO wrote on Minecraft 1.21.1 (handcrafted, see
 * {@code src/gametest/resources/enderio_tests/legacy_1_21_1}) and checks that it survives the upgrade.
 */
@ForEachTest(groups = "migration")
public class WorldMigrationTests {

    private static final String LEGACY = "/enderio_tests/legacy_1_21_1/";

    @GameTest
    @TestHolder(description = "1.21.1 saved data files are moved to data/enderio/<name>.dat in the 26.x dimension folders.")
    public static void savedDataFilesAreMoved(final DynamicTest test) {
        run(test, helper -> {
            Path world = tempDir();
            try {
                writeLegacy(world.resolve("data/enderio_traveldata.dat"), "traveldata");
                writeLegacy(world.resolve("DIM-1/data/enderio_conduit_network.dat"), "conduit_network");
                writeLegacy(world.resolve("DIM1/data/enderio_capacitor_bank_network.dat"), "conduit_network");
                writeLegacy(world.resolve("dimensions/somemod/somedim/data/enderio_traveldata.dat"), "traveldata");
                // An existing 26.x file must never be overwritten.
                writeLegacy(world.resolve("DIM-1/data/enderio_traveldata.dat"), "traveldata");
                writeLegacy(world.resolve("dimensions/minecraft/the_nether/data/enderio/traveldata.dat"), "conduit_network");

                int moved = LegacySavedDataMigration.migrate(world);
                helper.assertValueEqual(moved, 4, "migrated files");

                Path overworldTravel = world.resolve("dimensions/minecraft/overworld/data/enderio/traveldata.dat");
                helper.assertTrue(Files.isRegularFile(overworldTravel), "overworld travel data moved");
                helper.assertFalse(Files.exists(world.resolve("data/enderio_traveldata.dat")), "old overworld file removed");
                helper.assertTrue(Files.isRegularFile(world.resolve("dimensions/minecraft/the_nether/data/enderio/conduit_network.dat")),
                    "nether conduit networks moved");
                helper.assertTrue(Files.isRegularFile(world.resolve("dimensions/minecraft/the_end/data/enderio/capacitor_bank_network.dat")),
                    "end capacitor banks moved");
                helper.assertTrue(Files.isRegularFile(world.resolve("dimensions/somemod/somedim/data/enderio/traveldata.dat")),
                    "modded dimension travel data moved");
                helper.assertTrue(Files.isRegularFile(world.resolve("DIM-1/data/enderio_traveldata.dat")),
                    "conflicting legacy file left in place");

                // The moved file loads like a saved data file: {data: ..., DataVersion}.
                CompoundTag file = NbtIo.readCompressed(overworldTravel, NbtAccounter.unlimitedHeap());
                var travelData = new TravelTargetSavedData(file.getCompoundOrEmpty("data"), helper.getLevel().registryAccess());
                var target = travelData.getTravelTarget(new BlockPos(10, 64, -5));
                helper.assertTrue(target.isPresent(), "travel target loaded");
                var anchor = (AnchorTravelTarget) target.get();
                helper.assertValueEqual(anchor.name(), "Home", "anchor name");
                // minecraft:chain was renamed to minecraft:iron_chain after 1.21.1.
                helper.assertValueEqual(anchor.icon(), Items.IRON_CHAIN, "anchor icon");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } finally {
                deleteRecursively(world);
            }
        });
    }

    @GameTest
    @TestHolder(description = "A 1.21.1 machine keeps its redstone control attachment and upgrades the stacks in its inventory.")
    public static void legacyMachineLoads(final DynamicTest test) {
        run(test, helper -> {
            var machine = (AlloySmelterBlockEntity) load(helper, "alloy_smelter", EIOBlocks.ALLOY_SMELTER.get().defaultBlockState());
            helper.assertValueEqual(machine.getRedstoneControl(), RedstoneControl.NEVER_ACTIVE, "redstone control");

            var inventory = machine.getInventory();
            helper.assertValueEqual(inventory.getStackInSlot(0).getItem(), Items.IRON_CHAIN, "renamed item");
            helper.assertValueEqual(inventory.getStackInSlot(0).getCount(), 3, "renamed item count");

            var book = inventory.getStackInSlot(1);
            helper.assertValueEqual(book.getItem(), Items.ENCHANTED_BOOK, "enchanted book kept");
            var enchantments = book.get(DataComponents.STORED_ENCHANTMENTS);
            var sharpness = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            helper.assertValueEqual(enchantments == null ? 0 : enchantments.getLevel(sharpness), 3, "stored sharpness level");

            var ingot = inventory.getStackInSlot(2);
            helper.assertValueEqual(ingot.getCount(), 7, "named stack count");
            helper.assertValueEqual(ingot.getHoverName().getString(), "Legacy Ingot", "custom name (was a JSON string)");

            // Saving writes the new format: redstone control as a field, plus the version stamp.
            CompoundTag saved = machine.saveWithFullMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.contains(MachineNBTKeys.REDSTONE_CONTROL), "redstone control saved as a field");
            helper.assertValueEqual(saved.getIntOr(LegacyDataFixer.DATA_VERSION_KEY, 0), LegacyDataFixer.currentVersion(),
                "data version stamp");
        });
    }

    @GameTest
    @TestHolder(description = "A 1.21.1 legacy machine reads the bare-string redstone control attachment.")
    public static void legacyRedstoneControlAttachmentLoads(final DynamicTest test) {
        run(test, helper -> {
            var machine = (CreativePowerBlockEntity) load(helper, "creative_power", EIOBlocks.CREATIVE_POWER.get().defaultBlockState());
            helper.assertValueEqual(machine.getRedstoneControl(), RedstoneControl.ACTIVE_WITH_SIGNAL, "redstone control");
        });
    }

    @GameTest
    @TestHolder(description = "Paint saved as a block that vanilla renamed after 1.21.1 still resolves.")
    public static void legacyPaintLoads(final DynamicTest test) {
        run(test, helper -> {
            var painted = (SinglePaintedBlockEntity) load(helper, "painted_fence", EIOBlocks.PAINTED_FENCE.get().defaultBlockState());
            helper.assertValueEqual(painted.getPrimaryPaint().orElse(null), Blocks.IRON_CHAIN, "block entity paint");

            var paintComponent = BlockPaintData.CODEC.parse(NbtOps.INSTANCE, parse("{paint: \"minecraft:chain\"}"));
            helper.assertTrue(paintComponent.isSuccess(), "paint component parses");
            helper.assertValueEqual(paintComponent.getOrThrow().paint(), Blocks.IRON_CHAIN, "paint component");
        });
    }

    @GameTest
    @TestHolder(description = "A conduit bundle drops conduits that no longer exist instead of failing to load.")
    public static void legacyConduitBundleLoads(final DynamicTest test) {
        run(test, helper -> {
            var bundle = (ConduitBundleBlockEntity) load(helper, "conduit_bundle", EIOBlocks.CONDUIT_BUNDLE.get().defaultBlockState());
            var energy = helper.getLevel().registryAccess().lookupOrThrow(com.enderio.enderio.api.EnderIORegistries.Keys.CONDUIT)
                .getOrThrow(EIOConduits.ENERGY);
            helper.assertValueEqual(bundle.getConduits().size(), 1, "conduits kept");
            helper.assertTrue(bundle.hasConduitStrict(energy), "energy conduit kept");
            helper.assertValueEqual(bundle.getFacadeProvider().getItem(), Items.IRON_CHAIN, "facade item upgraded");
        });
    }

    @GameTest
    @TestHolder(description = "Entity data in a 1.21.1 soul is run through vanilla's entity fixer.")
    public static void legacySoulLoads(final DynamicTest test) {
        run(test, helper -> {
            var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var soul = Soul.CODEC.parse(ops, parse(readResource("soul"))).getOrThrow();
            helper.assertValueEqual(soul.entityType(), EntityTypes.WOLF, "entity type");

            var name = ComponentSerialization.CODEC.parse(ops, soul.entityTag().get("CustomName")).getOrThrow();
            helper.assertValueEqual(name.getString(), "Rex", "custom name (was a JSON string)");

            // Re-encoding stamps the version, so the data is not upgraded twice.
            var encoded = (CompoundTag) Soul.CODEC.encodeStart(ops, soul).getOrThrow();
            helper.assertValueEqual(encoded.getIntOr("data_version", 0), LegacyDataFixer.currentVersion(), "soul data version");
        });
    }

    @GameTest
    @TestHolder(description = "Item filter components with 1.21.1 stacks parse after upgrading the stacks.")
    public static void legacyItemFilterLoads(final DynamicTest test) {
        run(test, helper -> {
            var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var filter = EnderItemFilter.CODEC.parse(ops, parse(readResource("item_filter"))).getOrThrow();
            helper.assertTrue(filter.isDenyList(), "filter settings kept");
            helper.assertValueEqual(filter.matches().get(0).getItem(), Items.ENCHANTED_BOOK, "enchanted book kept");
            helper.assertValueEqual(filter.matches().get(1).getItem(), Items.IRON_CHAIN, "renamed item");
        });
    }

    // region Helpers

    private static void run(DynamicTest test, Consumer<EnderGameTestHelper> body) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 1, 1));
        test.onGameTest(EnderGameTestHelper.class, helper -> {
            body.accept(helper);
            helper.succeed();
        });
    }

    private static BlockEntity load(EnderGameTestHelper helper, String name, BlockState state) {
        CompoundTag tag = parse(readResource(name));
        BlockEntity blockEntity = BlockEntity.loadStatic(BlockPos.ZERO, state, tag, helper.getLevel().registryAccess());
        helper.assertTrue(blockEntity != null, "block entity " + name + " loads");
        return Objects.requireNonNull(blockEntity);
    }

    private static String readResource(String name) {
        try (InputStream in = WorldMigrationTests.class.getResourceAsStream(LEGACY + name + ".snbt")) {
            return new String(Objects.requireNonNull(in, "missing test resource " + name).readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static CompoundTag parse(String snbt) {
        try {
            return TagParser.parseCompoundFully(snbt);
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException("Invalid SNBT: " + snbt, e);
        }
    }

    private static void writeLegacy(Path file, String resource) throws IOException {
        Files.createDirectories(file.getParent());
        NbtIo.writeCompressed(parse(readResource(resource)), file);
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("enderio_migration_test");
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
