package com.enderio.enderio.gametests.conduits;

import com.enderio.core.common.util.LegacyDataFixer;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.bundle.AddConduitResult;
import com.enderio.enderio.api.conduits.connection.ConnectionStatus;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.api.conduits.network.node.NodeData;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.content.conduits.type.item.ItemConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.item.ItemConduitNodeData;
import com.enderio.enderio.gametests.util.EnderAssertException;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.StructureTemplateBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Conduits whose conduit is not registered (on 26.3: the Mekanism and Refined Storage conduits of
 * {@code enderio-modded-conduits}, whose modules wait for 26.3 builds of those mods) are kept in their bundle as
 * hidden conduits: their saved data survives save/load unchanged, they do nothing, and they come back once the conduit
 * is registered again. See {@code ConduitBundleBlockEntity#getHiddenConduitCount}.
 * <p>
 * {@code legacy_1_21_1/conduit_bundle_modded.snbt} is a bundle as Ender IO 1.21.1 saved it with Mekanism and Refined
 * Storage installed, written by hand from the 1.21.1 codecs (bundle: {@code ConduitBundleBlockEntity#saveAdditional};
 * Mekanism: {@code ChemicalConduitConnectionConfig}, {@code EnderChemicalFilter}; Refined Storage:
 * {@code RSConduitConnectionConfig}; git {@code 1.21.1:enderio-modded-conduits}). The real-world fixture has no modded
 * conduits.
 */
@ForEachTest(groups = "conduit.hidden")
public class HiddenConduitTests {

    private static final String LEGACY = "/enderio_tests/legacy_1_21_1/";

    // The ids 1.21.1 used (EnderIO.rl): MekanismModule.PRESSURIZED_CHEMICAL, RefinedStorageCommonModule.ConduitKeys.RS.
    private static final String CHEMICAL = "enderio:pressurized_chemical";
    private static final String RS = "enderio:rs";
    private static final Set<String> MODDED = Set.of(CHEMICAL, RS);

    // A test-only conduit (data/enderio_test/enderio/conduit/revived_conduit.json, an item conduit). Hiding it from the
    // registry lookup stands in for the addon that cannot register it yet; the real registry is the addon back again.
    private static final ResourceKey<Conduit<?, ?>> REVIVED = ResourceKey.create(EnderIORegistries.Keys.CONDUIT,
        Identifier.fromNamespaceAndPath("enderio_test", "revived_conduit"));

    // region Tests

    @GameTest
    @TestHolder(description = "A 1.21.1 bundle with Mekanism and Refined Storage conduits keeps them as hidden conduits, "
        + "unchanged over several save/load cycles, next to its item and energy conduits.")
    public static void legacyModdedConduitsAreKept(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 2, 1));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var item = helper.getConduit(EIOConduits.ITEM);
            var energy = helper.getConduit(EIOConduits.ENERGY);
            CompoundTag legacy = parse(readResource("conduit_bundle_modded"));
            // What the bundle sees: the 1.21.1 data after Ender IO's item stack upgrade (EnderBlockEntity).
            CompoundTag upgraded = LegacyDataFixer.fixNestedItemStacks(legacy.copy(), LegacyDataFixer.readVersion(legacy),
                Set.of("id", "x", "y", "z"));
            CompoundTag expectedHidden = hiddenEntries(upgraded);
            helper.assertValueEqual(expectedHidden.getListOrEmpty("Conduits").size(), 2, "modded conduits in the fixture");

            helper.startSequence()
                .thenExecute(() -> placeEmptyBundle(helper, 0, 1, 0))
                .thenExecute(() -> {
                    // Checked right away: the item conduit's connection has no chest here and is reset on the next tick.
                    load(helper, 0, 1, 0, legacy);
                    var bundle = helper.getConduitBundle(0, 1, 0, false);
                    helper.assertValueEqual(bundle.getConduits(), List.of(energy, item), "visible conduits");
                    helper.assertValueEqual(bundle.getHiddenConduitIds(), List.of(CHEMICAL, RS), "hidden conduits");
                    helper.assertValueEqual(bundle.getHiddenConduitCount(), 2, "hidden conduit count");
                    helper.assertFalse(bundle.isFull(), "bundle full with 4 of 9 conduits");

                    // The item conduit's own data is read as before.
                    var config = (ItemConduitConnectionConfig) bundle.getConnectionConfig(item, Direction.NORTH);
                    helper.assertTrue(config.isExtract(), "item conduit extract config kept");
                    helper.assertValueEqual(config.extractChannel(), DyeColor.YELLOW, "item conduit extract channel");
                    var nodeData = bundle.getConduitNode(item).getNodeData(com.enderio.enderio.init.EIOConduitTypes.NodeData.ITEM.get());
                    helper.assertValueEqual(nodeData == null ? -1 : nodeData.getIndex(Direction.NORTH), 1, "item conduit node data");

                    // Several save/load cycles: the hidden data is written back exactly as read, in the same place.
                    String previous = null;
                    for (int cycle = 1; cycle <= 3; cycle++) {
                        CompoundTag saved = save(helper, 0, 1, 0);
                        CompoundTag hidden = hiddenEntries(saved);
                        if (!hidden.equals(expectedHidden)) {
                            throw new EnderAssertException("Cycle " + cycle + ": hidden data changed.\nExpected: "
                                + expectedHidden + "\nSaved:    " + hidden);
                        }

                        helper.assertValueEqual(conduitIds(saved), conduitIds(legacy), "cycle " + cycle + " conduit order");

                        String canonical = canonical(hidden);
                        if (previous != null && !previous.equals(canonical)) {
                            throw new EnderAssertException("Cycle " + cycle + ": hidden data is not the same as before.");
                        }
                        previous = canonical;

                        load(helper, 0, 1, 0, saved);
                        helper.assertValueEqual(helper.getConduitBundle(0, 1, 0, false).getHiddenConduitIds(),
                            List.of(CHEMICAL, RS), "cycle " + cycle + " hidden conduits");
                    }

                    // Hidden conduits are server-side data only: the client gets their number, not their data.
                    CompoundTag updateTag = bundle.getUpdateTag(helper.getLevel().registryAccess());
                    helper.assertValueEqual(conduitIds(updateTag), List.of("enderio:energy", "enderio:item"), "update tag conduits");
                    helper.assertValueEqual(updateTag.getIntOr("HiddenConduitCount", 0), 2, "update tag hidden count");
                })
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "Item conduits in bundles with hidden conduits keep moving items.")
    public static void visibleConduitsKeepWorking(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 2, 4));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var item = helper.getConduit(EIOConduits.ITEM);
            var energy = helper.getConduit(EIOConduits.ENERGY);
            final int tickRate = item.value().type().getTickRate(item);
            CompoundTag modded = hiddenEntries(parse(readResource("conduit_bundle_modded")));

            helper.startSequence()
                .thenExecute(() -> helper.setBlock(0, 1, 0, Blocks.CHEST))
                .thenExecute(() -> helper.setBlock(0, 1, 3, Blocks.CHEST))
                .thenExecute(() -> helper.fillConduits(item, 0, 1, 1, 0, 1, 2))
                .thenExecute(() -> {
                    for (int z = 1; z <= 2; z++) {
                        helper.getConduitBundle(0, 1, z, false).addConduit(energy, null, helper.getPlayer());
                    }
                })
                .thenExecute(() -> helper.getConduitBundle(0, 1, 1, false).setConnectionConfig(item, Direction.NORTH,
                    ItemConduitConnectionConfig.DEFAULT.withIsExtract(true).withIsInsert(false)
                        .withExtractRedstoneControl(RedstoneControl.ALWAYS_ACTIVE)))
                .thenExecute(() -> helper.getConduitBundle(0, 1, 2, false).setConnectionConfig(item, Direction.SOUTH,
                    ItemConduitConnectionConfig.DEFAULT.withIsExtract(false).withIsInsert(true)))
                // Both bundles get the Mekanism and Refined Storage conduits as if loaded from an old world.
                .thenExecute(() -> {
                    for (int z = 1; z <= 2; z++) {
                        load(helper, 0, 1, z, withHidden(save(helper, 0, 1, z), modded));
                    }
                })
                .thenExecuteAfter(2, () -> {
                    for (int z = 1; z <= 2; z++) {
                        var bundle = helper.getConduitBundle(0, 1, z, false);
                        helper.assertValueEqual(bundle.getHiddenConduitCount(), 2, "hidden conduits at z=" + z);
                        helper.assertValueEqual(bundle.getConduits().size(), 2, "visible conduits at z=" + z);
                    }
                    helper.assertNetworksMatchBetween(item, 0, 1, 1, 0, 1, 2);
                    helper.assertNetworksMatchBetween(energy, 0, 1, 1, 0, 1, 2);
                })
                .thenExecute(() -> helper.insertIntoContainer(0, 1, 0, Items.DIRT, 1))
                .thenExecuteAfter(tickRate * 2, () -> helper.assertContainerHasExactly(0, 1, 3, Items.DIRT, 1))
                .thenExecute(() -> helper.assertContainerHasExactly(0, 1, 0, Items.DIRT, 0))
                .thenExecute(() -> helper.assertValueEqual(hiddenEntries(save(helper, 0, 1, 1)), modded,
                    "hidden data after the conduits worked"))
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "A hidden conduit becomes a real conduit with its connections, configs and node data once "
        + "its conduit is registered again, and connects to its neighbours.")
    public static void hiddenConduitIsRestored(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 2, 3));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var energy = helper.getConduit(EIOConduits.ENERGY);
            var registries = helper.getLevel().registryAccess();
            var revived = registries.lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(REVIVED);
            var config = ItemConduitConnectionConfig.DEFAULT.withIsExtract(true).withIsInsert(false)
                .withIsSelfFeed(true).withPriority(3).withExtractRedstoneControl(RedstoneControl.ALWAYS_ACTIVE);
            CompoundTag original = revivedBundle(registries, config);
            var savedWhileMissing = new AtomicReference<CompoundTag>();

            helper.startSequence()
                // The game without the conduit (the addon cannot register it): it is hidden and saved unchanged.
                .thenExecute(() -> placeEmptyBundle(helper, 0, 1, 2))
                .thenExecute(() -> load(helper, 0, 1, 2, original, withoutConduit(registries, REVIVED)))
                .thenExecute(() -> {
                    var bundle = helper.getConduitBundle(0, 1, 2, false);
                    helper.assertValueEqual(bundle.getConduits(), List.of(energy), "visible conduits while missing");
                    helper.assertValueEqual(bundle.getHiddenConduitIds(), List.of(REVIVED.identifier().toString()),
                        "hidden conduits while missing");
                    CompoundTag saved = save(helper, 0, 1, 2);
                    helper.assertValueEqual(saved.getListOrEmpty("Conduits"), original.getListOrEmpty("Conduits"), "saved conduits");
                    helper.assertValueEqual(saved.getListOrEmpty("Connections").get(1), original.getListOrEmpty("Connections").get(1),
                        "saved connections of the hidden conduit");
                    helper.assertValueEqual(saved.getListOrEmpty("NodeData"), original.getListOrEmpty("NodeData"), "saved node data");
                    savedWhileMissing.set(saved);
                })
                // The game with the conduit again: the saved data is loaded next to a chest.
                .thenExecute(() -> helper.setBlock(0, 1, 0, Blocks.CHEST))
                .thenExecute(() -> placeEmptyBundle(helper, 1, 1, 0))
                .thenExecute(() -> load(helper, 1, 1, 0, savedWhileMissing.get()))
                .thenExecuteAfter(5, () -> {
                    var bundle = helper.getConduitBundle(1, 1, 0, false);
                    helper.assertValueEqual(bundle.getHiddenConduitCount(), 0, "hidden conduits after restoring");
                    helper.assertTrue(bundle.hasConduitStrict(revived), "conduit restored");
                    helper.assertTrue(bundle.hasConduitStrict(energy), "energy conduit kept");
                    helper.assertValueEqual(bundle.getConnectionConfig(revived, Direction.WEST), config, "restored connection config");
                    helper.assertValueEqual(bundle.getConnectionStatus(revived, Direction.WEST), ConnectionStatus.CONNECTED_BLOCK,
                        "restored connection to the chest");
                    var nodeData = bundle.getConduitNode(revived).getNodeData(com.enderio.enderio.init.EIOConduitTypes.NodeData.ITEM.get());
                    helper.assertValueEqual(nodeData == null ? -1 : nodeData.getIndex(Direction.WEST), 2, "restored node data");
                })
                // Its connections re-form: a neighbour with the same conduit joins its network and gets its items.
                .thenExecute(() -> helper.setBlock(2, 1, 1, Blocks.CHEST))
                .thenExecute(() -> helper.placeConduit(revived, 2, 1, 0))
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(helper.getConduitBundle(1, 1, 0, false).getConnectionStatus(revived, Direction.EAST),
                        ConnectionStatus.CONNECTED_CONDUIT, "restored conduit connects to its neighbour");
                    helper.assertNetworksMatchBetween(revived, 1, 1, 0, 2, 1, 0);
                })
                .thenExecute(() -> helper.getConduitBundle(2, 1, 0, false).setConnectionConfig(revived, Direction.SOUTH,
                    ItemConduitConnectionConfig.DEFAULT.withIsExtract(false).withIsInsert(true)))
                .thenExecute(() -> helper.insertIntoContainer(0, 1, 0, Items.DIRT, 1))
                .thenExecuteAfter(revived.value().type().getTickRate(revived) * 3,
                    () -> helper.assertContainerHasExactly(2, 1, 1, Items.DIRT, 1))
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "Hidden conduits count towards the conduit limit of a bundle.")
    public static void hiddenConduitsCountTowardsTheLimit(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(1, 2, 1));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var fluid = helper.getConduit(EIOConduits.FLUID);
            CompoundTag tag = new CompoundTag();
            ListTag conduits = new ListTag();
            ListTag connections = new ListTag();
            conduits.add(StringTag.valueOf("enderio:energy"));
            connections.add(new ListTag());
            conduits.add(StringTag.valueOf("enderio:item"));
            connections.add(new ListTag());
            for (int i = 0; i < ConduitBundleBlockEntity.MAX_CONDUITS - 2; i++) {
                conduits.add(StringTag.valueOf("enderio_test:missing_" + i));
                connections.add(new ListTag());
            }
            tag.put("Conduits", conduits);
            tag.put("Connections", connections);
            LegacyDataFixer.stampVersion(tag);

            helper.startSequence()
                .thenExecute(() -> placeEmptyBundle(helper, 0, 1, 0))
                .thenExecute(() -> load(helper, 0, 1, 0, tag))
                .thenExecute(() -> {
                    var bundle = helper.getConduitBundle(0, 1, 0, false);
                    helper.assertValueEqual(bundle.getHiddenConduitCount(), ConduitBundleBlockEntity.MAX_CONDUITS - 2, "hidden conduits");
                    helper.assertTrue(bundle.isFull(), "bundle with 2 visible and 7 hidden conduits is full");
                    helper.assertFalse(bundle.canAddConduit(fluid), "a conduit can be added to a full bundle");
                    helper.assertTrue(bundle.addConduit(fluid, null, helper.getPlayer()) instanceof AddConduitResult.Blocked,
                        "adding a conduit to a full bundle is blocked");
                })
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "The probe copies and pastes only the visible conduits of bundles with hidden conduits, the "
        + "wrench ignores hidden conduits and removes the bundle with its last visible conduit.")
    public static void probeAndWrenchWithHiddenConduits(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 2, 1));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var energy = helper.getConduit(EIOConduits.ENERGY);
            CompoundTag modded = hiddenEntries(parse(readResource("conduit_bundle_modded")));

            helper.startSequence()
                .thenExecute(() -> helper.fillConduits(energy, 0, 1, 0, 1, 1, 0))
                .thenExecute(() -> {
                    for (int x = 0; x <= 1; x++) {
                        load(helper, x, 1, 0, withHidden(save(helper, x, 1, 0), modded));
                    }
                    placeEmptyBundle(helper, 2, 1, 0);
                    load(helper, 2, 1, 0, hiddenOnly(modded));
                })
                .thenExecuteAfter(2, () -> {
                    clearDrops(helper);
                    var a = helper.getConduitBundle(0, 1, 0, false);
                    var b = helper.getConduitBundle(1, 1, 0, false);
                    helper.assertValueEqual(a.getConnectionStatus(energy, Direction.EAST), ConnectionStatus.CONNECTED_CONDUIT,
                        "energy conduits connected");

                    // Probe: copy from A's east connection (sneaking), paste onto B's west connection.
                    var probe = new ItemStack(EIOItems.CONDUIT_PROBE.get());
                    probe.set(EIODataComponents.PROBE_STATE, ConduitProbeItem.State.COPY_PASTE);
                    var copier = player(helper, connectionHit(helper, 0, energy, Direction.EAST));
                    copier.setShiftKeyDown(true);
                    copier.setItemInHand(InteractionHand.MAIN_HAND, probe);
                    var copy = EIOItems.CONDUIT_PROBE.get().onItemUseFirst(probe, context(copier));
                    helper.assertValueEqual(copy, InteractionResult.SUCCESS, "probe copy");
                    var copied = probe.get(EIODataComponents.PROBE_CONFIG);
                    helper.assertValueEqual(copied == null ? Set.of() : copied.conduitData().keySet(),
                        Set.of(EIOConduits.ENERGY.identifier()), "copied conduits");

                    var paster = player(helper, connectionHit(helper, 1, energy, Direction.WEST));
                    paster.setItemInHand(InteractionHand.MAIN_HAND, probe);
                    var paste = EIOItems.CONDUIT_PROBE.get().onItemUseFirst(probe, context(paster));
                    helper.assertValueEqual(paste, InteractionResult.SUCCESS, "probe paste");
                    helper.assertValueEqual(b.getHiddenConduitCount(), 2, "hidden conduits after pasting");
                    helper.assertValueEqual(hiddenEntries(save(helper, 1, 1, 0)), modded, "hidden data after pasting");

                    // The probe on a bundle with only hidden conduits finds no connection.
                    var hiddenOnlyProbe = player(helper, centerHit(helper, 2));
                    hiddenOnlyProbe.setItemInHand(InteractionHand.MAIN_HAND, probe);
                    helper.assertValueEqual(EIOItems.CONDUIT_PROBE.get().onItemUseFirst(probe, context(hiddenOnlyProbe)),
                        InteractionResult.FAIL, "probe on a bundle with only hidden conduits");

                    // Wrench (not sneaking) on the bundle with only hidden conduits: nothing to wrench.
                    var wrencher = wrench(player(helper, centerHit(helper, 2)), false);
                    helper.assertValueEqual(helper.getConduitBundle(2, 1, 0, false).onWrenched(context(wrencher)),
                        InteractionResult.TRY_WITH_EMPTY_HAND, "wrench on a bundle with only hidden conduits");
                    helper.assertValueEqual(helper.getConduitBundle(2, 1, 0, false).getHiddenConduitCount(), 2,
                        "hidden conduits after wrenching");

                    // Wrench (sneaking) on A's energy conduit, its last visible conduit: the bundle goes, the hidden
                    // conduits are lost (logged), only the energy conduit drops.
                    var remover = wrench(player(helper, conduitHit(helper, 0, energy)), true);
                    helper.assertValueEqual(a.onWrenched(context(remover)), InteractionResult.SUCCESS, "wrench removes the conduit");
                    helper.assertTrue(helper.getConduitBundle(0, 1, 0, true) == null, "bundle removed with its last visible conduit");
                    assertDrops(helper, ConduitBlockItem.getStackFor(energy, 1));
                    helper.assertValueEqual(b.getHiddenConduitCount(), 2, "neighbour keeps its hidden conduits");
                })
                .thenSucceed();
        });
    }

    @GameTest
    @TestHolder(description = "Breaking a bundle with hidden conduits drops only its visible conduits. A bundle with only "
        + "hidden conduits has no collision, can still be targeted and broken, and drops nothing.")
    public static void breakingBundlesWithHiddenConduits(final DynamicTest test) {
        test.registerGameTestTemplate(() -> StructureTemplateBuilder.withSize(3, 2, 1));

        test.onGameTest(ConduitGameTestHelper.class, helper -> {
            var energy = helper.getConduit(EIOConduits.ENERGY);
            var item = helper.getConduit(EIOConduits.ITEM);
            CompoundTag modded = hiddenEntries(parse(readResource("conduit_bundle_modded")));

            helper.startSequence()
                .thenExecute(() -> {
                    helper.placeConduit(energy, 0, 1, 0);
                    helper.getConduitBundle(0, 1, 0, false).addConduit(item, null, helper.getPlayer());
                    load(helper, 0, 1, 0, withHidden(save(helper, 0, 1, 0), modded));
                    placeEmptyBundle(helper, 2, 1, 0);
                    load(helper, 2, 1, 0, hiddenOnly(modded));
                })
                .thenExecuteAfter(2, () -> {
                    clearDrops(helper);
                    var level = helper.getLevel();

                    // One of two visible conduits: the bundle stays with its hidden conduits.
                    helper.assertFalse(breakAsPlayer(helper, 0, conduitHit(helper, 0, item)), "breaking one of two conduits removed the bundle");
                    helper.assertValueEqual(helper.getConduitBundle(0, 1, 0, false).getHiddenConduitCount(), 2, "hidden conduits kept");
                    assertDrops(helper, ConduitBlockItem.getStackFor(item, 1));
                    clearDrops(helper);

                    // The last visible conduit: the bundle goes and only that conduit drops.
                    helper.assertTrue(breakAsPlayer(helper, 0, conduitHit(helper, 0, energy)), "breaking the last visible conduit kept the bundle");
                    helper.assertTrue(helper.getConduitBundle(0, 1, 0, true) == null, "bundle removed");
                    assertDrops(helper, ConduitBlockItem.getStackFor(energy, 1));
                    clearDrops(helper);

                    // Only hidden conduits: no collision, but an outline to find and break it.
                    BlockPos hiddenOnly = helper.absolutePos(new BlockPos(2, 1, 0));
                    var state = level.getBlockState(hiddenOnly);
                    helper.assertTrue(state.getCollisionShape(level, hiddenOnly, CollisionContext.empty()).isEmpty(),
                        "bundle with only hidden conduits has a collision shape");
                    helper.assertValueEqual(state.getShape(level, hiddenOnly, CollisionContext.empty()), Shapes.block(),
                        "outline of a bundle with only hidden conduits");
                    helper.assertTrue(breakAsPlayer(helper, 2, centerHit(helper, 2)), "breaking the bundle with only hidden conduits");
                    helper.assertTrue(helper.getConduitBundle(2, 1, 0, true) == null, "bundle with only hidden conduits removed");
                    assertDrops(helper);
                })
                .thenSucceed();
        });
    }

    // endregion

    // region Data helpers

    private static void placeEmptyBundle(ConduitGameTestHelper helper, int x, int y, int z) {
        helper.setBlock(x, y, z, EIOBlocks.CONDUIT_BUNDLE.get().defaultBlockState());
    }

    private static void load(ConduitGameTestHelper helper, int x, int y, int z, CompoundTag tag) {
        load(helper, x, y, z, tag, helper.getLevel().registryAccess());
    }

    private static void load(ConduitGameTestHelper helper, int x, int y, int z, CompoundTag tag, HolderLookup.Provider registries) {
        var bundle = helper.getConduitBundle(x, y, z, false);
        bundle.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        bundle.setChanged();
    }

    private static CompoundTag save(ConduitGameTestHelper helper, int x, int y, int z) {
        return helper.getConduitBundle(x, y, z, false).saveWithFullMetadata(helper.getLevel().registryAccess());
    }

    /**
     * The registries without one conduit, as if the mod that registers it was not installed.
     */
    private static HolderLookup.Provider withoutConduit(HolderLookup.Provider registries, ResourceKey<Conduit<?, ?>> hidden) {
        return HolderLookup.Provider.create(registries.listRegistries()
            .map(lookup -> lookup.key().equals(EnderIORegistries.Keys.CONDUIT) ? hide(lookup, hidden) : lookup));
    }

    @SuppressWarnings("unchecked")
    private static HolderLookup.RegistryLookup<?> hide(HolderLookup.RegistryLookup<?> lookup, ResourceKey<Conduit<?, ?>> hidden) {
        var conduits = (HolderLookup.RegistryLookup<Conduit<?, ?>>) lookup;
        return new HolderLookup.RegistryLookup.Delegate<Conduit<?, ?>>() {
            @Override
            public HolderLookup.RegistryLookup<Conduit<?, ?>> parent() {
                return conduits;
            }

            @Override
            public Optional<Holder.Reference<Conduit<?, ?>>> get(ResourceKey<Conduit<?, ?>> id) {
                return id.equals(hidden) ? Optional.empty() : conduits.get(id);
            }

            @Override
            public Stream<Holder.Reference<Conduit<?, ?>>> listElements() {
                return conduits.listElements().filter(holder -> !holder.is(hidden));
            }
        };
    }

    /**
     * Saved data of a bundle with an energy conduit and the test conduit (west: an extract connection with a config,
     * node data with a round robin index).
     */
    private static CompoundTag revivedBundle(HolderLookup.Provider registries, ItemConduitConnectionConfig config) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag tag = new CompoundTag();

        ListTag conduits = new ListTag();
        conduits.add(StringTag.valueOf("enderio:energy"));
        conduits.add(StringTag.valueOf(REVIVED.identifier().toString()));
        tag.put("Conduits", conduits);

        ListTag connections = new ListTag();
        connections.add(sides(Map.of()));
        CompoundTag west = new CompoundTag();
        west.putString("Side", "west");
        west.putString("Status", "connected_block");
        west.put("Config", ConnectionConfig.GENERIC_CODEC.encodeStart(ops, config).getOrThrow());
        connections.add(sides(Map.of(Direction.WEST, west)));
        tag.put("Connections", connections);

        ListTag nodeData = new ListTag();
        CompoundTag node = new CompoundTag();
        node.putString("Conduit", REVIVED.identifier().toString());
        node.put("Data", NodeData.GENERIC_CODEC.encodeStart(ops, new ItemConduitNodeData(Map.of(Direction.WEST, 2))).getOrThrow());
        nodeData.add(node);
        tag.put("NodeData", nodeData);

        LegacyDataFixer.stampVersion(tag);
        return tag;
    }

    private static ListTag sides(Map<Direction, CompoundTag> special) {
        ListTag list = new ListTag();
        for (Direction side : Direction.values()) {
            CompoundTag connection = special.get(side);
            if (connection == null) {
                connection = new CompoundTag();
                connection.putString("Side", side.getSerializedName());
                connection.putString("Status", "none");
            }
            list.add(connection);
        }
        return list;
    }

    /**
     * The entries of the modded conduits ({@link #MODDED}) in saved bundle data: their {@code Conduits} entries, the
     * matching {@code Connections} entries and their {@code NodeData} entries.
     */
    private static CompoundTag hiddenEntries(CompoundTag saved) {
        ListTag conduits = new ListTag();
        ListTag connections = new ListTag();
        ListTag nodeData = new ListTag();
        ListTag savedConduits = saved.getListOrEmpty("Conduits");
        ListTag savedConnections = saved.getListOrEmpty("Connections");
        for (int i = 0; i < savedConduits.size(); i++) {
            if (MODDED.contains(savedConduits.getStringOr(i, ""))) {
                conduits.add(savedConduits.get(i).copy());
                connections.add(i < savedConnections.size() ? savedConnections.get(i).copy() : new ListTag());
            }
        }

        for (Tag entry : saved.getListOrEmpty("NodeData")) {
            if (entry instanceof CompoundTag node && MODDED.contains(node.getStringOr("Conduit", ""))) {
                nodeData.add(node.copy());
            }
        }

        CompoundTag result = new CompoundTag();
        result.put("Conduits", conduits);
        result.put("Connections", connections);
        result.put("NodeData", nodeData);
        return result;
    }

    /** {@code saved} with the entries of {@code hidden} (see {@link #hiddenEntries}) appended. */
    private static CompoundTag withHidden(CompoundTag saved, CompoundTag hidden) {
        CompoundTag result = saved.copy();
        ListTag conduits = result.getListOrEmpty("Conduits").copy();
        ListTag connections = result.getListOrEmpty("Connections").copy();
        ListTag nodeData = result.getListOrEmpty("NodeData").copy();
        hidden.getListOrEmpty("Conduits").forEach(tag -> conduits.add(tag.copy()));
        hidden.getListOrEmpty("Connections").forEach(tag -> connections.add(tag.copy()));
        hidden.getListOrEmpty("NodeData").forEach(tag -> nodeData.add(tag.copy()));
        result.put("Conduits", conduits);
        result.put("Connections", connections);
        result.put("NodeData", nodeData);
        return result;
    }

    /** Bundle data with only the entries of {@code hidden}. */
    private static CompoundTag hiddenOnly(CompoundTag hidden) {
        CompoundTag result = hidden.copy();
        LegacyDataFixer.stampVersion(result);
        return result;
    }

    private static List<String> conduitIds(CompoundTag saved) {
        List<String> ids = new ArrayList<>();
        ListTag conduits = saved.getListOrEmpty("Conduits");
        for (int i = 0; i < conduits.size(); i++) {
            ids.add(conduits.getStringOr(i, conduits.get(i).toString()));
        }
        return ids;
    }

    /**
     * Every tag type and value with compound keys sorted. Not the raw NBT bytes: their compound key order depends on
     * the map implementation (vanilla's {@code HashMap}, Lithium's {@code alloc.nbt} replaces it), so equal data can
     * be written in a different key order, which is not a change.
     */
    private static String canonical(CompoundTag tag) {
        return new SnbtPrinterTagVisitor().visit(tag);
    }

    private static String readResource(String name) {
        try (InputStream in = HiddenConduitTests.class.getResourceAsStream(LEGACY + name + ".snbt")) {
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

    // endregion

    // region Player helpers

    private static TargetingFakePlayer player(ConduitGameTestHelper helper, BlockHitResult hit) {
        return new TargetingFakePlayer(helper.getLevel(), hit);
    }

    private static TargetingFakePlayer wrench(TargetingFakePlayer player, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(EIOItems.YETA_WRENCH.get()));
        return player;
    }

    private static UseOnContext context(TargetingFakePlayer player) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND, player.hit);
    }

    private static boolean breakAsPlayer(ConduitGameTestHelper helper, int x, BlockHitResult hit) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 1, 0));
        var player = player(helper, hit);
        var state = helper.getLevel().getBlockState(pos);
        // Spelled like ConduitBreakTests: the Fabric build rewrites this call to its glue (enderio-fabric/build.gradle.kts).
        return state.onDestroyedByPlayer(helper.getLevel(), pos, player, player.getMainHandItem(), true,
            helper.getLevel().getFluidState(pos));
    }

    private static BlockHitResult centerHit(ConduitGameTestHelper helper, int x) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 1, 0));
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }

    private static BlockHitResult conduitHit(ConduitGameTestHelper helper, int x, Holder<Conduit<?, ?>> target) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 1, 0));
        var bundle = helper.getConduitBundle(x, 1, 0, false);
        for (AABB box : bundle.getShape().getShapeFor(target).toAabbs()) {
            var hit = new BlockHitResult(box.getCenter().add(pos.getX(), pos.getY(), pos.getZ()), Direction.NORTH, pos, false);
            if (target.equals(bundle.getShape().getConduit(pos, hit))) {
                return hit;
            }
        }

        throw new EnderAssertException("Could not create a player hit for conduit " + target.getRegisteredName());
    }

    private static BlockHitResult connectionHit(ConduitGameTestHelper helper, int x, Holder<Conduit<?, ?>> target, Direction side) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 1, 0));
        var bundle = helper.getConduitBundle(x, 1, 0, false);
        for (AABB box : bundle.getShape().getShapeFor(target).toAabbs()) {
            var hit = new BlockHitResult(box.getCenter().add(pos.getX(), pos.getY(), pos.getZ()), side, pos, false);
            var connection = bundle.getShape().getConnectionFromHit(pos, hit);
            if (connection != null && connection.getFirst() == side && target.equals(connection.getSecond())) {
                return hit;
            }
        }

        throw new EnderAssertException("Could not create a player hit for the " + side + " connection of "
            + target.getRegisteredName());
    }

    private static class TargetingFakePlayer extends FakePlayer {
        private final BlockHitResult hit;

        private TargetingFakePlayer(ServerLevel level, BlockHitResult hit) {
            super(level, new GameProfile(UUID.randomUUID(), "[EnderIO] hidden conduit test"));
            this.hit = hit;
        }

        @Override
        public HitResult pick(double distance, float partialTick, boolean includeFluids) {
            return hit;
        }
    }

    private static void assertDrops(ConduitGameTestHelper helper, ItemStack... expectedDrops) {
        List<ItemStack> actual = itemDrops(helper);
        List<ItemStack> unmatched = new ArrayList<>(actual);
        for (ItemStack expected : expectedDrops) {
            if (!unmatched.removeIf(stack -> stack.getCount() == expected.getCount()
                && ItemStack.isSameItemSameComponents(stack, expected))) {
                throw new EnderAssertException("Expected drop " + expected + " not found in " + actual);
            }
        }

        if (!unmatched.isEmpty()) {
            throw new EnderAssertException("Unexpected drops: " + unmatched);
        }
    }

    private static List<ItemStack> itemDrops(ConduitGameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper)).stream().map(ItemEntity::getItem).toList();
    }

    private static void clearDrops(ConduitGameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper)).forEach(ItemEntity::discard);
    }

    private static AABB area(ConduitGameTestHelper helper) {
        return new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(4.0);
    }

    // endregion
}
