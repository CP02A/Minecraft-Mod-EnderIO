package com.enderio.enderio.screenshottests.harness;

import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Settings of a screenshot run, read from system properties (set by the Gradle run configuration).
 *
 * @param enabled           {@code enderio.screenshots.run}: the harness does nothing unless this is true, so the test
 *                          mod can also be loaded in a normal dev client
 * @param outputDir         {@code enderio.screenshots.output}: where screenshots and reports go
 * @param referencesDir     {@code enderio.screenshots.references}: reference images, optional
 * @param updateReferences  {@code enderio.screenshots.update_references}: overwrite the references
 * @param filter            {@code enderio.screenshots.filter}: comma separated scenario names, empty = all
 * @param timeoutSeconds    {@code enderio.screenshots.timeout}: hard limit for the whole run
 */
public record HarnessSettings(boolean enabled, Path outputDir, @Nullable Path referencesDir, boolean updateReferences, String filter,
                              int timeoutSeconds) {

    public static final String WORLD_NAME = "enderio_screenshot_tests";
    public static final long WORLD_SEED = 1146L;

    public static HarnessSettings fromSystemProperties(Path gameDirectory) {
        String output = System.getProperty("enderio.screenshots.output");
        String references = System.getProperty("enderio.screenshots.references");
        return new HarnessSettings(
            Boolean.getBoolean("enderio.screenshots.run"),
            output == null || output.isBlank() ? gameDirectory.resolve("screenshot-tests") : Path.of(output),
            references == null || references.isBlank() ? null : Path.of(references),
            Boolean.getBoolean("enderio.screenshots.update_references"),
            System.getProperty("enderio.screenshots.filter", ""),
            Integer.getInteger("enderio.screenshots.timeout", 25 * 60));
    }
}
