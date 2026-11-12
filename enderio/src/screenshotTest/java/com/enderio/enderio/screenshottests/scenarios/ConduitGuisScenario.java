package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.client.content.conduits.gui.ConduitScreen;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.conduits.menu.ConduitMenu;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.fluid.FluidConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.item.ItemConduit;
import com.enderio.enderio.content.conduits.type.item.ItemConduitConnectionConfig;
import com.enderio.enderio.content.conduits.type.redstone.RedstoneConduitConnectionConfig;
import com.enderio.enderio.content.filters.item.general.DamageFilterMode;
import com.enderio.enderio.content.filters.item.general.EnderItemFilter;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduits;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The conduit screen for each base conduit type, opened on a configured connection: insert/extract checkboxes and
 * their labels (drawn by {@code IOConduitScreenType}; the labels were invisible once, colour without alpha), channel
 * colour buttons, redstone control, round robin/self feed, priority, a filter in the item conduit's extract filter
 * slot, the empty insert filter slot's tooltip, and the conduit selection buttons on the right.
 */
public final class ConduitGuisScenario implements ScreenshotScenario {

    /** Item conduit filter slot positions, relative to the screen's top left (see {@code ItemConduit}). */
    private static final int INSERT_FILTER_SLOT_X = 23;
    private static final int INSERT_FILTER_SLOT_Y = 71;

    @Override
    public String name() {
        return "conduit_guis";
    }

    @Override
    public List<String> screenshots() {
        return List.of("gui_conduit_item", "gui_conduit_item_slot_tooltip", "gui_conduit_fluid", "gui_conduit_energy",
            "gui_conduit_redstone");
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            // One bundle, a neighbour per conduit type: chest (items), tank (fluids), capacitor bank (energy),
            // redstone lamp (redstone).
            scene.block(-1, 0, 0, Blocks.CHEST, Direction.EAST);
            scene.block(0, 0, -1, EIOBlocks.FLUID_TANK.get());
            scene.block(0, 0, 1, EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get());
            scene.block(1, 0, 0, Blocks.REDSTONE_LAMP);
            scene.conduits(0, 0, 0, EIOConduits.ITEM, EIOConduits.FLUID, EIOConduits.ENERGY, EIOConduits.REDSTONE);

            var bundle = bundle(scene);
            configure(scene, bundle, EIOConduits.ITEM, Direction.WEST, ItemConduitConnectionConfig.DEFAULT
                .withIsInsert(true)
                .withIsExtract(true)
                .withExtractChannel(DyeColor.BLUE)
                .withExtractRedstoneControl(RedstoneControl.ACTIVE_WITH_SIGNAL)
                .withIsRoundRobin(true)
                .withPriority(3));
            configure(scene, bundle, EIOConduits.FLUID, Direction.NORTH, FluidConduitConnectionConfig.DEFAULT
                .withIsInsert(true)
                .withExtractRedstoneControl(RedstoneControl.ACTIVE_WITHOUT_SIGNAL)
                .withPriority(1));
            configure(scene, bundle, EIOConduits.ENERGY, Direction.SOUTH, EnergyConduitConnectionConfig.DEFAULT
                .withIsExtract(false));
            configure(scene, bundle, EIOConduits.REDSTONE, Direction.EAST, RedstoneConduitConnectionConfig.DEFAULT
                .withIsInsert(true)
                .withInsertChannel(DyeColor.YELLOW)
                .withIsStrongOutputSignal(true));

            // A configured filter in the item conduit's extract filter slot; the insert filter slot stays empty.
            List<ItemStack> matches = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
            matches.set(0, new ItemStack(Items.IRON_INGOT));
            matches.set(1, new ItemStack(Items.REDSTONE));
            var filter = new ItemStack(EIOItems.BASIC_ITEM_FILTER.get());
            filter.set(EIODataComponents.ITEM_FILTER, new EnderItemFilter(matches, false, false, DamageFilterMode.IGNORE));
            bundle.getConnectionInventory(conduit(scene, EIOConduits.ITEM), Direction.WEST)
                .setStackInSlot(ItemConduit.EXTRACT_FILTER_SLOT, filter);

            scene.player().getInventory().clearContent();
        });

        Shots.hud(context, false);
        Scene scene = context.computeOnServer(Scene::of);
        // The menu checks the player's distance to the bundle.
        Shots.camera(context, scene.center(0, 1.5, 3), scene.center(0, 0, 0), "creative");

        open(context, EIOConduits.ITEM, Direction.WEST);
        Shots.mouse(context, 1, 1);
        context.takeScreenshot("gui_conduit_item");
        int[] origin = context.computeOnClient(mc -> {
            var screen = (ConduitScreen) mc.gui.screen();
            return new int[] { screen.getLeftPos(), screen.getTopPos() };
        });
        Shots.mouse(context, origin[0] + INSERT_FILTER_SLOT_X + 8, origin[1] + INSERT_FILTER_SLOT_Y + 8);
        context.takeScreenshot("gui_conduit_item_slot_tooltip");
        Shots.closeScreen(context);

        open(context, EIOConduits.FLUID, Direction.NORTH);
        context.takeScreenshot("gui_conduit_fluid");
        Shots.closeScreen(context);

        open(context, EIOConduits.ENERGY, Direction.SOUTH);
        context.takeScreenshot("gui_conduit_energy");
        Shots.closeScreen(context);

        open(context, EIOConduits.REDSTONE, Direction.EAST);
        context.takeScreenshot("gui_conduit_redstone");
        Shots.closeScreen(context);
    }

    /** Opens the conduit menu the way the bundle does on a right click on a connection. */
    private static void open(ClientTestContext context, ResourceKey<Conduit<?, ?>> conduit, Direction side) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            ConduitMenu.openConduitMenu(scene.player(), bundle(scene), side, conduit(scene, conduit));
        });
        context.waitFor(mc -> mc.gui.screen() instanceof ConduitScreen, 100, "conduit screen for " + conduit.identifier());
        Shots.mouse(context, 1, 1);
        context.waitTicks(5);
    }

    private static void configure(Scene scene, ConduitBundleBlockEntity bundle, ResourceKey<Conduit<?, ?>> conduit,
        Direction side, ConnectionConfig config) {
        bundle.setConnectionConfig(conduit(scene, conduit), side, config);
    }

    private static ConduitBundleBlockEntity bundle(Scene scene) {
        if (!(scene.level().getBlockEntity(scene.pos(0, 0, 0)) instanceof ConduitBundleBlockEntity bundle)) {
            throw new IllegalStateException("No conduit bundle at " + scene.pos(0, 0, 0));
        }
        return bundle;
    }

    private static Holder<Conduit<?, ?>> conduit(Scene scene, ResourceKey<Conduit<?, ?>> key) {
        return scene.level().registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(key);
    }
}
