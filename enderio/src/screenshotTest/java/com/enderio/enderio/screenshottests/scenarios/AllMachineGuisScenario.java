package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.content.machines.drain.DrainBlockEntity;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Every machine screen that {@code guis} does not open (that one keeps the six original shots and their references).
 * Opened by right click like a player, with some contents where a machine shows them (tanks, slots, labels such as
 * the obelisk ranges, the powered spawner's mode and entity, the enchanter's cost).
 * <p>
 * Not covered: the niard (behind the {@code niard} feature flag, which the screenshot world does not enable).
 */
public final class AllMachineGuisScenario implements ScreenshotScenario {

    private record Gui(String name, Supplier<? extends Block> block, Consumer<Placed> setup) {
        Gui(String name, Supplier<? extends Block> block) {
            this(name, block, placed -> {
            });
        }
    }

    /** A placed machine: the scene and its x position. */
    private record Placed(Scene scene, int x) {
        void insert(ItemStack stack) {
            scene.insert(x, 0, 0, stack);
        }

        void fill(FluidStack fluid) {
            scene.fillTank(x, 0, 0, fluid);
        }

        /** The drain's tank only accepts the fluid it is draining from the world, so it is set directly. */
        void fillDrain(FluidStack fluid) {
            var pos = scene.pos(x, 0, 0);
            if (!(scene.level().getBlockEntity(pos) instanceof DrainBlockEntity drain)) {
                throw new IllegalStateException("No drain at " + pos);
            }
            drain.getFluidTank().setFluid(fluid.copy());
            drain.setChanged();
            var state = scene.level().getBlockState(pos);
            scene.level().sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        }
    }

    private static final List<Gui> GUIS = List.of(
        new Gui("gui_slice_and_splice", EIOBlocks.SLICE_AND_SPLICE),
        new Gui("gui_impulse_hopper", EIOBlocks.IMPULSE_HOPPER, p -> p.insert(new ItemStack(Items.REDSTONE, 4))),
        new Gui("gui_soul_binder", EIOBlocks.SOUL_BINDER, p -> p.insert(SoulVialItem.forSoul(Soul.of(EntityTypes.PIG)))),
        new Gui("gui_powered_spawner", EIOBlocks.POWERED_SPAWNER),
        new Gui("gui_vacuum_chest", EIOBlocks.VACUUM_CHEST),
        new Gui("gui_xp_vacuum", EIOBlocks.XP_VACUUM),
        new Gui("gui_crafter", EIOBlocks.CRAFTER),
        new Gui("gui_drain", EIOBlocks.DRAIN, p -> p.fillDrain(new FluidStack(Fluids.WATER, 1_000))),
        new Gui("gui_wired_charger", EIOBlocks.WIRED_CHARGER, p -> p.insert(new ItemStack(EIOItems.TRAVEL_STAFF.get()))),
        new Gui("gui_wireless_charger", EIOBlocks.WIRELESS_CHARGER),
        new Gui("gui_soul_engine", EIOBlocks.SOUL_ENGINE),
        new Gui("gui_xp_obelisk", EIOBlocks.XP_OBELISK, p -> p.fill(new FluidStack(EIOFluids.XP_JUICE.source().get(), 5_000))),
        new Gui("gui_farming_station", EIOBlocks.FARMING_STATION),
        new Gui("gui_inhibitor_obelisk", EIOBlocks.INHIBITOR_OBELISK),
        new Gui("gui_aversion_obelisk", EIOBlocks.AVERSION_OBELISK),
        new Gui("gui_relocator_obelisk", EIOBlocks.RELOCATOR_OBELISK),
        new Gui("gui_attractor_obelisk", EIOBlocks.ATTRACTOR_OBELISK),
        new Gui("gui_weather_obelisk", EIOBlocks.WEATHER_OBELISK),
        new Gui("gui_vat", EIOBlocks.VAT, p -> p.fill(new FluidStack(Fluids.WATER, 4_000))),
        new Gui("gui_fluid_tank", EIOBlocks.FLUID_TANK, p -> p.fill(new FluidStack(Fluids.LAVA, 8_000))),
        new Gui("gui_enchanter", EIOBlocks.ENCHANTER));

    /**
     * Machines per row: x from -9 to 9 in steps of 2. The cameras must not see past the scene area (|x| <= 16): the
     * decoration scenario's glass row reaches x = +-18, which {@code Scene#reset} does not clear, so wider rows made
     * the shots depend on whether that scenario ran before.
     */
    private static final int BATCH = 10;

    @Override
    public String name() {
        return "all_machine_guis";
    }

    @Override
    public List<String> screenshots() {
        return GUIS.stream().map(Gui::name).toList();
    }

    @Override
    public void run(ClientTestContext context) {
        Shots.hud(context, false);
        for (int start = 0; start < GUIS.size(); start += BATCH) {
            List<Gui> batch = GUIS.subList(start, Math.min(GUIS.size(), start + BATCH));
            List<String> setupProblems = new ArrayList<>();
            context.runOnServer(server -> {
                var scene = Scene.of(server);
                scene.reset();
                for (int i = 0; i < batch.size(); i++) {
                    Gui gui = batch.get(i);
                    int x = x(i);
                    scene.block(x, 0, 0, gui.block().get(), Direction.SOUTH);
                    try {
                        gui.setup().accept(new Placed(scene, x));
                    } catch (RuntimeException e) {
                        // Contents are decoration: report, but still take the shot of the screen.
                        setupProblems.add(gui.name() + ": " + e.getMessage());
                    }
                }
                scene.player().getInventory().clearContent();
            });
            setupProblems.forEach(problem -> context.info("all_machine_guis", "setup skipped for " + problem));

            Scene scene = context.computeOnServer(Scene::of);
            for (int i = 0; i < batch.size(); i++) {
                Gui gui = batch.get(i);
                Shots.camera(context, scene.center(x(i), 1.12, 2.5), scene.center(x(i), 0, 0), "creative");
                Shots.openBlockScreen(context, scene.pos(x(i), 0, 0), Direction.SOUTH);
                Shots.mouse(context, 1, 1);
                context.takeScreenshot(gui.name());
                Shots.closeScreen(context);
            }
        }
    }

    private static int x(int index) {
        return -9 + index * 2;
    }
}
