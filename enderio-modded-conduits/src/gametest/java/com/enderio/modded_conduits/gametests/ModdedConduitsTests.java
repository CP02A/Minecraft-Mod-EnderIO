package com.enderio.modded_conduits.gametests;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.testframework.conf.FrameworkConfiguration;
import net.neoforged.testframework.impl.MutableTestFramework;
import net.neoforged.testframework.summary.JUnitSummaryDumper;

import java.nio.file.Path;

/**
 * Game tests of the modded conduits, run with the integrated mods installed
 * ({@code ./gradlew :enderio-modded-conduits:runGameTestServer}).
 */
@Mod(ModdedConduitsTests.MOD_ID)
public class ModdedConduitsTests {

    public static final String MOD_ID = "enderio_modded_conduits_tests";

    public ModdedConduitsTests(IEventBus eventBus, ModContainer container) {
        final MutableTestFramework framework = FrameworkConfiguration
            .builder(Identifier.fromNamespaceAndPath(MOD_ID, "tests"))
            .dumpers(new JUnitSummaryDumper(Path.of(System.getProperty("enderio.gametest.junit_dir", "../build/test-results/gameTestServer"))))
            .build()
            .create();

        framework.init(eventBus, container);

        NeoForge.EVENT_BUS.addListener((final RegisterCommandsEvent event) -> {
            final LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("tests");
            framework.registerCommands(node);
            event.getDispatcher().register(node);
        });
    }
}
