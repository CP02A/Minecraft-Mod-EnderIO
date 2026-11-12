package com.enderio.enderio.screenshottests.check;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenshotCheckTests {

    private static final int MISSING_MAGENTA = 0xFFF800F8;
    private static final int BLACK = 0xFF000000;

    /** A noisy grass/stone-ish scene: plenty of colour, no magenta. */
    private static ArgbImage scene(int width, int height, long seed) {
        Random random = new Random(seed);
        ArgbImage image = ArgbImage.blank(width, height, 0xFF7FA0FF);
        for (int y = height / 2; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int g = 90 + random.nextInt(60);
                image.set(x, y, ArgbImage.argb(40 + random.nextInt(30), g, 30 + random.nextInt(20)));
            }
        }

        return image;
    }

    /** Paints Minecraft's missing texture (8x8 checker, scaled) with the given brightness. */
    private static void paintMissingTexture(ArgbImage image, int x0, int y0, int size, float shade) {
        int cell = Math.max(1, size / 2);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean magenta = ((x / cell) + (y / cell)) % 2 == 0;
                int base = magenta ? MISSING_MAGENTA : BLACK;
                int r = (int) (ArgbImage.red(base) * shade);
                int g = (int) (ArgbImage.green(base) * shade);
                int b = (int) (ArgbImage.blue(base) * shade);
                image.set(x0 + x, y0 + y, ArgbImage.argb(r, g, b));
            }
        }
    }

    @Test
    void detectsMissingTextureOnABlock() {
        var image = scene(320, 180, 1);
        paintMissingTexture(image, 100, 60, 32, 0.8f);
        var result = MissingTextureDetector.DEFAULT.analyze(image);
        assertTrue(result.detected(), result.describe());
        assertTrue(result.checkerCells() > 0, result.describe());
        assertEquals(100, result.minX());
        assertEquals(60, result.minY());
    }

    @Test
    void detectsShadedAndMipmappedMissingTexture() {
        var image = scene(320, 180, 2);
        // Far away and mip-mapped: magenta and black blend into dark magenta.
        for (int y = 20; y < 30; y++) {
            for (int x = 20; x < 30; x++) {
                image.set(x, y, ArgbImage.argb(124, 0, 124));
            }
        }

        assertTrue(MissingTextureDetector.DEFAULT.analyze(image).detected());
    }

    @Test
    void ignoresCleanSceneAndPurpleTextures() {
        var image = scene(320, 180, 3);
        // Ender-ish purple (much more blue than red) and pink (lots of green) must not count.
        for (int y = 10; y < 60; y++) {
            for (int x = 10; x < 60; x++) {
                image.set(x, y, ArgbImage.argb(110, 40, 200));
                image.set(x + 100, y, ArgbImage.argb(240, 150, 200));
                // The big item filters' magenta stripes (Ender IO texture, #FF26FF).
                image.set(x + 200, y, ArgbImage.argb(255, 38, 255));
            }
        }

        var result = MissingTextureDetector.DEFAULT.analyze(image);
        assertFalse(result.detected(), result.describe());
        assertEquals(0, result.magentaPixels());
    }

    @Test
    void ignoresAFewStrayPixels() {
        var image = scene(320, 180, 4);
        image.set(5, 5, MISSING_MAGENTA);
        image.set(6, 5, MISSING_MAGENTA);
        var result = MissingTextureDetector.DEFAULT.analyze(image);
        assertFalse(result.detected());
        assertEquals(2, result.magentaPixels());
    }

    @Test
    void detectsBlankFrames() {
        assertTrue(BlankImageDetector.DEFAULT.analyze(ArgbImage.blank(64, 64, BLACK)).blank());
        assertFalse(BlankImageDetector.DEFAULT.analyze(scene(64, 64, 5)).blank());
    }

    @Test
    void comparisonToleratesNoiseButNotChanges() {
        var reference = scene(200, 100, 6);
        var noisy = new ArgbImage(200, 100, reference.pixels().clone());
        Random random = new Random(7);
        for (int i = 0; i < noisy.pixels().length; i++) {
            int p = noisy.pixels()[i];
            int d = random.nextInt(9) - 4;
            noisy.pixels()[i] = ArgbImage.argb(clamp(ArgbImage.red(p) + d), clamp(ArgbImage.green(p) + d), clamp(ArgbImage.blue(p) + d));
        }

        var same = ImageComparison.DEFAULT.compare(reference, noisy);
        assertTrue(same.matches(), same.describe());
        assertEquals(0, same.differingPixels());

        var changed = new ArgbImage(200, 100, reference.pixels().clone());
        paintMissingTexture(changed, 50, 20, 40, 1f);
        var different = ImageComparison.DEFAULT.compare(reference, changed);
        assertFalse(different.matches(), different.describe());
        assertTrue(different.differingPixels() > 0);

        var resized = ImageComparison.DEFAULT.compare(reference, scene(100, 100, 6));
        assertTrue(resized.sizeMismatch());
        assertFalse(resized.matches());
    }

    @Test
    void logScannerFindsEnderIOModelProblemsOnly() {
        var lines = List.of(
            "[12:00:01] [Worker-Main-3/WARN] [net.minecraft.client.resources.model.sprite.MaterialBaker/]: Missing textures in model enderio:block/alloy_smelter:",
            "    minecraft:textures/atlas/blocks.png:enderio:block/alloy_smelter_front",
            "[12:00:01] [Worker-Main-3/WARN] [net.minecraft.client.resources.model.sprite.MaterialBaker/]: Missing textures in model othermod:block/thing:",
            "    minecraft:textures/atlas/blocks.png:othermod:block/thing",
            "[12:00:02] [Render thread/WARN] [ModelManager/]: Missing block model: enderio:block/conduit",
            "[12:00:03] [Render thread/INFO] [EnderIO/]: Loaded enderio:block/alloy_smelter fine",
            "[12:00:04] [Render thread/WARN] [ItemModelResolver/]: Missing item model for location enderio:soul_vial");

        var problems = LogScanner.forNamespaces("enderio").scan(lines);
        assertEquals(3, problems.size(), String.join("\n---\n", problems));
        assertTrue(problems.get(0).contains("alloy_smelter_front"), "continuation line is part of the entry");

        assertEquals(4, LogScanner.forNamespaces("*").scan(lines).size());
    }

    @Test
    void logScannerFindsJeiTransferErrorsForEnderIOMenus() {
        var lines = List.of(
            "[12:00:01] [Render thread/ERROR] [mezz.jei.library.transfer.BasicRecipeTransferHandler/]: Recipe Transfer helper class "
                + "mezz.jei.library.transfer.BasicRecipeTransferInfo does not work for container class "
                + "com.enderio.enderio.content.machines.alloy.AlloySmelterMenu. The Player is not able to move items out of Crafting Slot number 1",
            "[12:00:02] [Render thread/ERROR] [mezz.jei.library.transfer.BasicRecipeTransferHandler/]: Recipe View class "
                + "mezz.jei.library.transfer.BasicRecipeTransferInfo does not work for container class "
                + "com.enderio.enderio.content.machines.sag_mill.SagMillMenu. The Recipe View has more input slots (2) than the number of inventory crafting slots (1)",
            "[12:00:03] [Render thread/ERROR] [mezz.jei.library.transfer.BasicRecipeTransferHandler/]: Recipe Transfer helper class "
                + "mezz.jei.library.transfer.BasicRecipeTransferInfo does not work for container class "
                + "com.othermod.SomeMenu. The Player is not able to move items out of Crafting Slot number 1");

        var problems = LogScanner.forNamespaces("enderio").scan(lines);
        assertEquals(2, problems.size(), String.join("\n---\n", problems));
    }

    @Test
    void verifierComparesUpdatesAndReports(@TempDir Path dir) throws IOException {
        Path shots = dir.resolve("screenshots");
        Path refs = dir.resolve("references");
        Files.createDirectories(shots);
        scene(160, 90, 8).write(shots.resolve("machines.png"));
        Files.writeString(shots.resolve(ScreenshotVerifier.MANIFEST_FILE), "machines\nconduits\n");

        var settings = ScreenshotVerifier.Settings.defaults(refs, shots.resolve(ScreenshotVerifier.DIFF_DIR));

        // No references yet: a warning, plus a failure for the screenshot that was never taken.
        var first = new ScreenshotVerifier(settings).checkDirectory(shots);
        assertTrue(first.stream().anyMatch(f -> f.test().equals("conduits") && f.severity() == ScreenshotVerifier.Severity.FAIL), first.toString());
        assertTrue(first.stream().anyMatch(f -> f.test().equals("machines") && f.severity() == ScreenshotVerifier.Severity.WARN), first.toString());

        // Regenerate references, then the same screenshot matches.
        new ScreenshotVerifier(settings.withUpdateReferences(true)).checkDirectory(shots);
        assertTrue(Files.isRegularFile(refs.resolve("machines.png")));
        var image = ArgbImage.read(shots.resolve("machines.png"));
        assertFalse(ScreenshotVerifier.hasFailures(new ScreenshotVerifier(settings).checkScreenshot("machines", image)));

        // A broken render fails and writes a diff image.
        paintMissingTexture(image, 10, 10, 40, 1f);
        var broken = new ScreenshotVerifier(settings).checkScreenshot("machines", image);
        assertTrue(ScreenshotVerifier.hasFailures(broken));
        assertTrue(broken.stream().anyMatch(f -> f.message().startsWith("missing texture")), broken.toString());
        assertTrue(broken.stream().anyMatch(f -> f.message().startsWith("differs from reference")), broken.toString());
        assertTrue(Files.isRegularFile(shots.resolve("diff/machines.png")));

        // Run result and reports.
        assertTrue(ScreenshotVerifier.hasFailures(ScreenshotVerifier.checkRunResult(shots)));
        Files.writeString(shots.resolve(ScreenshotVerifier.RESULT_FILE), "PASSED\n");
        assertFalse(ScreenshotVerifier.hasFailures(ScreenshotVerifier.checkRunResult(shots)));

        Path junit = dir.resolve("junit.xml");
        ScreenshotVerifier.writeJUnitXml(junit, "screenshots", broken);
        String xml = Files.readString(junit);
        assertTrue(xml.contains("<failure"), xml);
        assertTrue(xml.contains("name=\"machines\""), xml);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
