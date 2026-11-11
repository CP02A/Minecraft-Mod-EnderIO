package com.enderio.enderio.screenshottests.check;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Checks screenshots for missing textures, blank frames and differences to reference images, and writes a report.
 * <p>
 * Used in two places:
 * <ul>
 *     <li>inside the game, right after each capture (fails the run early, see the screenshot test harness);</li>
 *     <li>after the run, from Gradle ({@code checkScreenshots}), via {@link #main(String[])}. This part does not
 *     depend on Minecraft or a mod loader, so the Fabric run can be verified the same way.</li>
 * </ul>
 */
public final class ScreenshotVerifier {

    /** File the in-game harness writes when it finishes; contains {@code PASSED} or the failures. */
    public static final String RESULT_FILE = "result.txt";
    /** File the in-game harness writes up front, one expected screenshot name per line. */
    public static final String MANIFEST_FILE = "manifest.txt";
    public static final String REPORT_FILE = "report.txt";
    public static final String DIFF_DIR = "diff";

    public enum Severity { FAIL, WARN, INFO }

    public record Finding(String test, Severity severity, String message) {
        @Override
        public String toString() {
            return severity + " [" + test + "] " + message;
        }
    }

    public record Settings(Path referencesDir, Path diffDir, boolean updateReferences, boolean requireReferences,
                           MissingTextureDetector missingTextures, BlankImageDetector blankImages, ImageComparison comparison) {
        public static Settings defaults(Path referencesDir, Path diffDir) {
            return new Settings(referencesDir, diffDir, false, false, MissingTextureDetector.DEFAULT, BlankImageDetector.DEFAULT,
                ImageComparison.DEFAULT);
        }

        public Settings withUpdateReferences(boolean update) {
            return new Settings(referencesDir, diffDir, update, requireReferences, missingTextures, blankImages, comparison);
        }

        public Settings withRequireReferences(boolean require) {
            return new Settings(referencesDir, diffDir, updateReferences, require, missingTextures, blankImages, comparison);
        }

        public Settings withComparison(ImageComparison comparison) {
            return new Settings(referencesDir, diffDir, updateReferences, requireReferences, missingTextures, blankImages, comparison);
        }
    }

    private final Settings settings;

    public ScreenshotVerifier(Settings settings) {
        this.settings = settings;
    }

    public Settings settings() {
        return settings;
    }

    /** Checks one screenshot. {@code name} is the file name without {@code .png}. */
    public List<Finding> checkScreenshot(String name, ArgbImage image) {
        List<Finding> findings = new ArrayList<>();

        var missing = settings.missingTextures().analyze(image);
        if (missing.detected()) {
            findings.add(new Finding(name, Severity.FAIL, "missing texture: " + missing.describe()));
        } else if (missing.magentaPixels() > 0) {
            findings.add(new Finding(name, Severity.INFO, missing.describe() + " (below threshold)"));
        }

        var blank = settings.blankImages().analyze(image);
        if (blank.blank()) {
            findings.add(new Finding(name, Severity.FAIL, "blank screenshot: " + blank.describe()));
        }

        if (settings.referencesDir() != null) {
            Path reference = settings.referencesDir().resolve(name + ".png");
            try {
                if (settings.updateReferences()) {
                    image.write(reference);
                    findings.add(new Finding(name, Severity.INFO, "reference updated: " + reference));
                } else if (Files.isRegularFile(reference)) {
                    var result = settings.comparison().compare(ArgbImage.read(reference), image);
                    if (!result.matches()) {
                        Path diff = settings.diffDir().resolve(name + ".png");
                        result.diffImage().write(diff);
                        findings.add(new Finding(name, Severity.FAIL, "differs from reference: " + result.describe() + ", diff: " + diff));
                    } else {
                        findings.add(new Finding(name, Severity.INFO, "matches reference: " + result.describe()));
                    }
                } else {
                    findings.add(new Finding(name, settings.requireReferences() ? Severity.FAIL : Severity.WARN,
                        "no reference image at " + reference));
                }
            } catch (IOException e) {
                findings.add(new Finding(name, Severity.FAIL, "could not compare with the reference: " + e));
            }
        }

        return findings;
    }

    /** Checks every screenshot in a directory (not recursive, so {@code diff/} is skipped). */
    public List<Finding> checkDirectory(Path screenshotsDir) throws IOException {
        List<Finding> findings = new ArrayList<>();
        Map<String, Path> screenshots = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(screenshotsDir)) {
            files.filter(p -> p.getFileName().toString().endsWith(".png")).sorted()
                .forEach(p -> screenshots.put(p.getFileName().toString().replaceFirst("\\.png$", ""), p));
        }

        Path manifest = screenshotsDir.resolve(MANIFEST_FILE);
        if (Files.isRegularFile(manifest)) {
            for (String expected : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
                if (!expected.isBlank() && !screenshots.containsKey(expected.strip())) {
                    findings.add(new Finding(expected.strip(), Severity.FAIL, "screenshot was not taken"));
                }
            }
        }

        for (var entry : screenshots.entrySet()) {
            findings.addAll(checkScreenshot(entry.getKey(), ArgbImage.read(entry.getValue())));
        }

        return findings;
    }

    public static List<Finding> checkRunResult(Path screenshotsDir) throws IOException {
        Path result = screenshotsDir.resolve(RESULT_FILE);
        if (!Files.isRegularFile(result)) {
            return List.of(new Finding("client-run", Severity.FAIL, "no " + RESULT_FILE + ": the client did not finish the screenshot run (crash or timeout?)"));
        }

        List<String> lines = Files.readAllLines(result, StandardCharsets.UTF_8);
        if (!lines.isEmpty() && lines.getFirst().strip().equals("PASSED")) {
            return List.of(new Finding("client-run", Severity.INFO, "client run passed"));
        }

        return List.of(new Finding("client-run", Severity.FAIL, "client run failed:\n" + String.join("\n", lines)));
    }

    public static List<Finding> checkLog(Path logFile, LogScanner scanner) throws IOException {
        if (!Files.isRegularFile(logFile)) {
            return List.of(new Finding("log", Severity.WARN, "log file not found: " + logFile));
        }

        return scanner.scan(logFile).stream().map(problem -> new Finding("log", Severity.FAIL, problem)).toList();
    }

    public static boolean hasFailures(List<Finding> findings) {
        return findings.stream().anyMatch(f -> f.severity() == Severity.FAIL);
    }

    public static void writeReport(Path file, List<Finding> findings) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        List<String> lines = new ArrayList<>();
        lines.add(hasFailures(findings) ? "FAILED" : "PASSED");
        findings.forEach(f -> lines.add(f.toString()));
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    /** One JUnit test case per test name, so CI can show screenshot results next to the other test results. */
    public static void writeJUnitXml(Path file, String suiteName, List<Finding> findings) throws IOException {
        Map<String, List<Finding>> byTest = new LinkedHashMap<>();
        findings.forEach(f -> byTest.computeIfAbsent(f.test(), k -> new ArrayList<>()).add(f));
        long failures = byTest.values().stream().filter(ScreenshotVerifier::hasFailures).count();

        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append(String.format(Locale.ROOT, "<testsuite name=\"%s\" tests=\"%d\" failures=\"%d\" errors=\"0\" skipped=\"0\">\n",
            escape(suiteName), byTest.size(), failures));
        for (var entry : byTest.entrySet()) {
            xml.append("  <testcase classname=\"").append(escape(suiteName)).append("\" name=\"").append(escape(entry.getKey())).append("\">\n");
            for (Finding f : entry.getValue()) {
                if (f.severity() == Severity.FAIL) {
                    xml.append("    <failure message=\"").append(escape(firstLine(f.message()))).append("\">")
                        .append(escape(f.message())).append("</failure>\n");
                }
            }

            String out = entry.getValue().stream().filter(f -> f.severity() != Severity.FAIL).map(Finding::toString)
                .reduce((a, b) -> a + "\n" + b).orElse("");
            if (!out.isEmpty()) {
                xml.append("    <system-out>").append(escape(out)).append("</system-out>\n");
            }

            xml.append("  </testcase>\n");
        }

        xml.append("</testsuite>\n");
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, xml, StandardCharsets.UTF_8);
    }

    private static String firstLine(String s) {
        int nl = s.indexOf('\n');
        return nl < 0 ? s : s.substring(0, nl);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * Post-run verification for Gradle.
     * <pre>
     * --screenshots DIR          screenshots written by the client run (required)
     * --references DIR           reference images (optional; without it only the image checks run)
     * --update-references        copy the screenshots over the references instead of comparing
     * --require-references       a missing reference is a failure instead of a warning
     * --require-run-result       fail if the client did not write result.txt with PASSED
     * --log FILE                 game log to scan for model/texture errors
     * --namespace NS             namespace whose log problems count (repeatable, default enderio, * = all)
     * --pixel-tolerance N        per-channel tolerance for the reference comparison (default 32)
     * --max-diff-ratio R         allowed fraction of differing pixels (default 0.02)
     * --junit FILE               write a JUnit XML report
     * </pre>
     * Exits with 1 if anything failed.
     */
    public static void main(String[] args) throws IOException {
        Path screenshots = null;
        Path references = null;
        Path log = null;
        Path junit = null;
        boolean update = false;
        boolean requireReferences = false;
        boolean requireRunResult = false;
        List<String> namespaces = new ArrayList<>();
        int tolerance = ImageComparison.DEFAULT.pixelTolerance();
        double ratio = ImageComparison.DEFAULT.maxDiffRatio();

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--screenshots" -> screenshots = Path.of(args[++i]);
                case "--references" -> references = Path.of(args[++i]);
                case "--update-references" -> update = true;
                case "--require-references" -> requireReferences = true;
                case "--require-run-result" -> requireRunResult = true;
                case "--log" -> log = Path.of(args[++i]);
                case "--namespace" -> namespaces.add(args[++i]);
                case "--pixel-tolerance" -> tolerance = Integer.parseInt(args[++i]);
                case "--max-diff-ratio" -> ratio = Double.parseDouble(args[++i]);
                case "--junit" -> junit = Path.of(args[++i]);
                default -> throw new IllegalArgumentException("Unknown argument " + args[i]);
            }
        }

        if (screenshots == null) {
            throw new IllegalArgumentException("--screenshots is required");
        }

        if (namespaces.isEmpty()) {
            namespaces.add("enderio");
        }

        List<Finding> findings = new ArrayList<>();
        if (requireRunResult) {
            findings.addAll(checkRunResult(screenshots));
        }

        if (Files.isDirectory(screenshots)) {
            var settings = Settings.defaults(references, screenshots.resolve(DIFF_DIR))
                .withUpdateReferences(update)
                .withRequireReferences(requireReferences)
                .withComparison(new ImageComparison(tolerance, ratio));
            findings.addAll(new ScreenshotVerifier(settings).checkDirectory(screenshots));
        } else {
            findings.add(new Finding("screenshots", Severity.FAIL, "no screenshot directory " + screenshots));
        }

        if (log != null) {
            findings.addAll(checkLog(log, new LogScanner(LogScanner.DEFAULT_PATTERNS, namespaces)));
        }

        findings.forEach(System.out::println);
        if (Files.isDirectory(screenshots)) {
            writeReport(screenshots.resolve(REPORT_FILE), findings);
        }

        if (junit != null) {
            writeJUnitXml(junit, "screenshots", findings);
        }

        if (hasFailures(findings)) {
            System.out.println("Screenshot verification FAILED");
            System.exit(1);
        }

        System.out.println("Screenshot verification passed");
    }
}
