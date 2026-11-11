package com.enderio.enderio.screenshottests.harness;

import com.enderio.enderio.screenshottests.api.ClientTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Creates and leaves the deterministic test world with vanilla client API: a fresh superflat world ("flat" preset, as
 * used by vanilla's own test worlds), fixed seed, creative, peaceful, cheats on. Mod data packs are enabled
 * automatically by the loader. A Fabric driver may use Fabric's {@code TestWorldBuilder} instead.
 */
public final class TestWorld {

    private TestWorld() {
    }

    public static void open(ClientTestContext context, Path gameDirectory) {
        deleteOldWorld(gameDirectory.resolve("saves").resolve(HarnessSettings.WORLD_NAME));

        context.runOnClient(mc -> {
            var settings = new LevelSettings(HarnessSettings.WORLD_NAME, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(HarnessSettings.WORLD_NAME, settings,
                new WorldOptions(HarnessSettings.WORLD_SEED, false, false), WorldPresets::createTestWorldDimensions, new TitleScreen());
        });

        context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null && mc.hasSingleplayerServer(),
            20 * 120, "world loaded");
        context.waitTicks(20);
    }

    public static void close(ClientTestContext context) {
        context.runOnClient(mc -> mc.disconnectFromWorld(Component.literal("Screenshot tests finished")));
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 20 * 60, "world closed");
    }

    private static void deleteOldWorld(Path dir) {
        if (!Files.isDirectory(dir)) {
            return;
        }

        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not delete the old test world " + dir, e);
        }
    }
}
