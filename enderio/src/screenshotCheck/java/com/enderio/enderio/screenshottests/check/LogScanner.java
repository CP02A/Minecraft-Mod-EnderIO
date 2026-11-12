package com.enderio.enderio.screenshottests.check;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Finds model / texture / blockstate loading problems in a game log.
 * <p>
 * The patterns are the warnings Minecraft 26.3 logs while baking models and stitching atlases. A log entry only counts
 * if it also mentions one of the watched namespaces (by default {@code enderio}), so problems of other mods or of
 * vanilla in a dev environment do not fail Ender IO's tests. Multi-line entries ("Missing textures in model x:" followed
 * by indented sprite names) are joined before matching. A class name in one of the namespaces' packages
 * ({@code com.enderio....}) also counts, for JEI's recipe transfer errors, which name the menu class.
 */
public final class LogScanner {

    public static final List<Pattern> DEFAULT_PATTERNS = List.of(
        "Missing textures in model",
        "Missing texture references in model",
        "Missing sprite:",
        "Using missing texture",
        "Unable to find texture",
        "Couldn't load texture",
        "Failed to load texture",
        "Missing block model",
        "Missing item model",
        "Missing model for variant",
        "Exception loading blockstate definition",
        "Failed to load blockstate definition",
        "Unable to bake (item )?model",
        "Failed to load model",
        "Couldn't parse item model",
        "Failed to open item model",
        "Requested a model that was not discovered",
        "Rejecting block model",
        // JEI's recipe transfer validation (BasicRecipeTransferHandler): a transfer handler whose slots JEI cannot use.
        // These name the menu class (com.enderio...), not a resource id.
        "Recipe Transfer helper .* does not work for container",
        "Recipe View .* does not work for container"
    ).stream().map(p -> Pattern.compile(p, Pattern.CASE_INSENSITIVE)).toList();

    private static final Pattern ENTRY_START = Pattern.compile("^\\[[^\\]]*\\d\\d:\\d\\d:\\d\\d");

    private final List<Pattern> patterns;
    private final List<String> namespaces;

    public LogScanner(List<Pattern> patterns, List<String> namespaces) {
        this.patterns = List.copyOf(patterns);
        this.namespaces = namespaces.stream().map(n -> n.toLowerCase(Locale.ROOT)).toList();
    }

    public static LogScanner forNamespaces(String... namespaces) {
        return new LogScanner(DEFAULT_PATTERNS, List.of(namespaces));
    }

    /** Checks one already complete log message (e.g. from a live log appender). */
    public boolean isProblem(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        boolean watched = namespaces.isEmpty() || namespaces.contains("*")
            || namespaces.stream().anyMatch(ns -> lower.contains(ns + ":") || lower.contains(ns + "/")
                || lower.contains("com." + ns + "."));
        return watched && patterns.stream().anyMatch(p -> p.matcher(message).find());
    }

    /** Scans log lines, joining continuation lines (lines not starting with a timestamp) to their entry. */
    public List<String> scan(List<String> lines) {
        List<String> problems = new ArrayList<>();
        StringBuilder entry = null;
        for (String line : lines) {
            if (entry == null || ENTRY_START.matcher(line).find()) {
                if (entry != null && isProblem(entry.toString())) {
                    problems.add(entry.toString());
                }

                entry = new StringBuilder(line);
            } else {
                entry.append('\n').append(line);
            }
        }

        if (entry != null && isProblem(entry.toString())) {
            problems.add(entry.toString());
        }

        return problems;
    }

    public List<String> scan(Path logFile) throws IOException {
        return scan(Files.readAllLines(logFile, StandardCharsets.UTF_8));
    }
}
