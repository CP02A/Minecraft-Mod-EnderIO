package com.enderio.enderio.foundation.migration;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Moves Ender IO's saved data files from their 1.21.1 location to the 26.x one.
 * <p>
 * Up to 1.21.1, saved data was stored as {@code <dimension>/data/enderio_<name>.dat}, and the overworld, nether and end
 * used the world folder, {@code DIM-1} and {@code DIM1}. Since 26.1 every dimension lives in
 * {@code dimensions/<namespace>/<path>/} and saved data ids are namespaced: {@code data/enderio/<name>.dat}.
 * Vanilla's file fixer ({@code DimensionStorageFileFix}) only moves vanilla's own files, so ours stay behind.
 * <p>
 * Runs on {@link ServerAboutToStartEvent}: after vanilla's file fixer, before any level (and so any saved data) is
 * loaded. The file contents are unchanged: the format is the same, and the files carry their own {@code DataVersion}.
 */
@EventBusSubscriber
public final class LegacySavedDataMigration {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * 1.21.1 file name (without .dat) -> path below {@code data/} in 26.x (without .dat).
     */
    public static final Map<String, String> FILES = Map.of(
        "enderio_conduit_network", "enderio/conduit_network",
        "enderio_traveldata", "enderio/traveldata",
        "enderio_capacitor_bank_network", "enderio/capacitor_bank_network");

    private LegacySavedDataMigration() {
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        migrate(event.getServer().getWorldPath(LevelResource.ROOT));
    }

    /**
     * Move all legacy Ender IO saved data files of the world at {@code worldRoot}.
     *
     * @return the number of files moved.
     */
    public static int migrate(Path worldRoot) {
        int moved = 0;
        for (DataFolder folder : dataFolders(worldRoot)) {
            for (var file : FILES.entrySet()) {
                Path oldFile = folder.oldFolder().resolve(file.getKey() + ".dat");
                if (!Files.isRegularFile(oldFile)) {
                    continue;
                }

                Path newFile = folder.newFolder().resolve(file.getValue() + ".dat");
                if (Files.exists(newFile)) {
                    LOGGER.warn("Not migrating legacy Ender IO data {}: {} already exists. The old file is left in place.",
                        oldFile, newFile);
                    continue;
                }

                try {
                    Files.createDirectories(newFile.getParent());
                    try {
                        Files.move(oldFile, newFile, StandardCopyOption.ATOMIC_MOVE);
                    } catch (AtomicMoveNotSupportedException e) {
                        Files.move(oldFile, newFile);
                    }
                    moved++;
                    LOGGER.info("Migrated legacy Ender IO data {} to {}", oldFile, newFile);
                } catch (IOException e) {
                    LOGGER.error("Failed to migrate legacy Ender IO data {} to {}", oldFile, newFile, e);
                }
            }
        }

        return moved;
    }

    private record DataFolder(Path oldFolder, Path newFolder) {
    }

    private static List<DataFolder> dataFolders(Path worldRoot) {
        Path dimensions = worldRoot.resolve("dimensions");
        List<DataFolder> folders = new ArrayList<>();

        // Vanilla dimensions moved from the world root, DIM-1 and DIM1.
        folders.add(new DataFolder(worldRoot.resolve("data"), dimensions.resolve("minecraft/overworld/data")));
        folders.add(new DataFolder(worldRoot.resolve("DIM-1/data"), dimensions.resolve("minecraft/the_nether/data")));
        folders.add(new DataFolder(worldRoot.resolve("DIM1/data"), dimensions.resolve("minecraft/the_end/data")));

        // Modded dimensions were already stored in dimensions/<namespace>/<path>; only the file name changed.
        if (Files.isDirectory(dimensions)) {
            try (Stream<Path> namespaces = Files.list(dimensions)) {
                for (Path namespace : namespaces.filter(Files::isDirectory).toList()) {
                    try (Stream<Path> paths = Files.list(namespace)) {
                        for (Path dimension : paths.filter(Files::isDirectory).toList()) {
                            Path data = dimension.resolve("data");
                            folders.add(new DataFolder(data, data));
                        }
                    }
                }
            } catch (IOException e) {
                LOGGER.error("Failed to list dimensions of {} for the Ender IO data migration", worldRoot, e);
            }
        }

        return folders;
    }
}
