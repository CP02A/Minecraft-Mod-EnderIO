package com.enderio.enderio.screenshottests.scenarios;

import com.enderio.enderio.content.machines.capacitor_bank.CapacitorTier;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.screenshottests.api.ClientTestContext;
import com.enderio.enderio.screenshottests.api.ScreenshotScenario;
import com.enderio.enderio.screenshottests.scene.Scene;
import com.enderio.enderio.screenshottests.scene.Shots;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Supplier;

/** Opens the screens of key machines the way a player does (right click) and captures them. */
public final class MachineGuisScenario implements ScreenshotScenario {

    private record Gui(String name, int x, Supplier<? extends Block> block) {
    }

    private static final List<Gui> GUIS = List.of(
        new Gui("gui_alloy_smelter", -6, EIOBlocks.ALLOY_SMELTER),
        new Gui("gui_sag_mill", -3, EIOBlocks.SAG_MILL),
        new Gui("gui_stirling_generator", 0, EIOBlocks.STIRLING_GENERATOR),
        new Gui("gui_capacitor_bank", 3, () -> EIOBlocks.CAPACITOR_BANKS.get(CapacitorTier.BASIC).get()),
        new Gui("gui_travel_anchor", 6, EIOBlocks.TRAVEL_ANCHOR),
        new Gui("gui_painting_machine", 9, EIOBlocks.PAINTING_MACHINE));

    @Override
    public String name() {
        return "guis";
    }

    @Override
    public List<String> screenshots() {
        return GUIS.stream().map(Gui::name).toList();
    }

    @Override
    public void run(ClientTestContext context) {
        context.runOnServer(server -> {
            var scene = Scene.of(server);
            scene.reset();
            for (Gui gui : GUIS) {
                scene.block(gui.x(), 0, 0, gui.block().get(), Direction.SOUTH);
            }

            // Some slot contents so item rendering inside the screens is covered too.
            scene.insert(-6, 0, 0, new ItemStack(EIOItems.BASIC_CAPACITOR.get()));
            scene.insert(-6, 0, 0, new ItemStack(Items.IRON_INGOT, 8));
            scene.insert(-3, 0, 0, new ItemStack(Items.COBBLESTONE, 16));
            scene.insert(0, 0, 0, new ItemStack(EIOItems.BASIC_CAPACITOR.get()));
            scene.insert(0, 0, 0, new ItemStack(Items.COAL, 8));

            scene.player().getInventory().clearContent();
        });

        Shots.hud(context, false);
        Scene scene = context.computeOnServer(Scene::of);
        for (Gui gui : GUIS) {
            Shots.camera(context, scene.center(gui.x(), 1.12, 2.5), scene.center(gui.x(), 0, 0), "creative");
            Shots.openBlockScreen(context, scene.pos(gui.x(), 0, 0), Direction.SOUTH);
            context.takeScreenshot(gui.name());
            Shots.closeScreen(context);
        }
    }
}
