package com.enderio.enderio.tests.client;

import com.enderio.core.client.icon.EnumIconMap;
import com.enderio.core.common.lang.EnumLangMap;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Mechanical client checks that need the real classes (the static ones are in {@code checkClientSources}):
 * <ul>
 *     <li>every translation key held by a {@code *Lang} class or an {@link EnumLangMap} is in the generated
 *     {@code en_us.json} (a missing key shows as the raw key in game);</li>
 *     <li>every key mapping and key mapping category has a translation;</li>
 *     <li>every {@link EnumIconMap} icon (machine modes, redstone control, filters, glass) exists as a GUI sprite.</li>
 * </ul>
 * Keys in {@code en_us.json} below a prefix the Lang classes own that no field uses are printed as possibly dead.
 */
public class ClientResourceCoverageTests {

    private static final Pattern KEY_MAPPING = Pattern.compile("new KeyMapping\\(\\s*\"([^\"]+)\"");
    private static final Pattern KEY_CATEGORY = Pattern.compile("new KeyMapping\\.Category\\(\\s*EnderIO\\.rl\\(\"([^\"]+)\"\\)\\)");

    private static Path projectDir;
    private static Set<String> enUs;
    private static List<Path> javaFiles;

    @BeforeAll
    static void load() throws IOException {
        projectDir = Path.of(System.getProperty("enderio.projectDir", System.getProperty("user.dir")));
        Path lang = projectDir.resolve("src/generated/resources/assets/enderio/lang/en_us.json");
        JsonObject json = JsonParser.parseString(Files.readString(lang, StandardCharsets.UTF_8)).getAsJsonObject();
        enUs = json.keySet();
        try (Stream<Path> files = Files.walk(projectDir.resolve("src/main/java"))) {
            javaFiles = files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    public void langClassKeysAreTranslated() throws Exception {
        Map<String, String> keys = collectLangKeys();
        Assertions.assertFalse(keys.isEmpty(), "no Lang classes found below " + projectDir);

        Map<String, String> missing = new TreeMap<>(keys);
        missing.keySet().removeAll(enUs);
        Assertions.assertTrue(missing.isEmpty(), () -> "Translation keys used in code but missing from en_us.json "
                + "(add them to EIOLanguageProvider and run datagen):\n" + format(missing));

        // Reverse direction: report only, a key may also be built at runtime.
        Set<String> prefixes = keys.keySet().stream().map(ClientResourceCoverageTests::ownedPrefix).collect(Collectors.toSet());
        Set<String> unused = enUs.stream()
                .filter(k -> prefixes.contains(ownedPrefix(k)) && !keys.containsKey(k))
                .collect(Collectors.toCollection(TreeSet::new));
        if (!unused.isEmpty()) {
            System.out.println("[ClientResourceCoverageTests] en_us.json keys below a Lang class prefix that no field uses ("
                    + unused.size() + "):\n  " + String.join("\n  ", unused));
        }
    }

    @Test
    public void keyMappingsAreTranslated() throws IOException {
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Path file : javaFiles) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            for (var m = KEY_MAPPING.matcher(text); m.find(); found++) {
                if (!enUs.contains(m.group(1))) {
                    missing.add(m.group(1) + " (" + projectDir.relativize(file) + ")");
                }
            }
            for (var m = KEY_CATEGORY.matcher(text); m.find(); found++) {
                // KeyMapping.Category#label: Component.translatable(id.toLanguageKey("key.category"))
                String key = "key.category.enderio." + m.group(1);
                if (!enUs.contains(key)) {
                    missing.add(key + " (" + projectDir.relativize(file) + ")");
                }
            }
        }
        Assertions.assertTrue(found > 0, "no key mappings found");
        Assertions.assertTrue(missing.isEmpty(), () -> "Key mappings without translation:\n  " + String.join("\n  ", missing));
    }

    @Test
    public void enumIconsExist() throws Exception {
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Path file : javaFiles) {
            if (!file.getFileName().toString().endsWith("EnumIcons.java")) {
                continue;
            }
            Class<?> type = Class.forName(className(file));
            for (Field field : staticFields(type, EnumIconMap.class)) {
                Map<?, ?> icons = (Map<?, ?>) privateField(EnumIconMap.class, "icons").get(field.get(null));
                for (var entry : icons.entrySet()) {
                    found++;
                    Identifier id = (Identifier) entry.getValue();
                    String resource = "src/main/resources/assets/" + id.getNamespace() + "/textures/gui/sprites/" + id.getPath() + ".png";
                    if (!Files.isRegularFile(projectDir.resolve(resource))) {
                        missing.add(type.getSimpleName() + "." + field.getName() + "[" + entry.getKey() + "]: " + resource);
                    }
                }
            }
        }
        Assertions.assertTrue(found > 0, "no EnumIconMap icons found");
        Assertions.assertTrue(missing.isEmpty(), () -> "Missing GUI sprites for enum icons:\n  " + String.join("\n  ", missing));
    }

    /**
     * Conduits (datapack registry, also the bundled modded conduits): the conduit screen's selection button draws
     * {@code <ns>:conduit_icon/<id>}, the bundle model the {@code texture}/{@code active_texture} block sprites, and
     * the name comes from {@code description}.
     */
    @Test
    public void conduitIconsTexturesAndNamesExist() throws IOException {
        List<Path> projects = List.of(projectDir, projectDir.resolveSibling("enderio-modded-conduits"));
        Set<String> lang = new TreeSet<>(enUs);
        Path moddedLang = projects.get(1).resolve("src/generated/resources/assets/enderio/lang/en_us.json");
        if (Files.isRegularFile(moddedLang)) {
            lang.addAll(JsonParser.parseString(Files.readString(moddedLang, StandardCharsets.UTF_8)).getAsJsonObject().keySet());
        }

        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Path project : projects) {
            Path conduits = project.resolve("src/generated/resources/data/enderio/enderio/conduit");
            if (!Files.isDirectory(conduits)) {
                continue;
            }
            try (Stream<Path> files = Files.list(conduits)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                    found++;
                    String id = file.getFileName().toString().replace(".json", "");
                    JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                    requireAsset(projects, "assets/enderio/textures/gui/sprites/conduit_icon/" + id + ".png", id, missing);
                    for (String textureField : List.of("texture", "active_texture")) {
                        if (json.has(textureField)) {
                            Identifier texture = Identifier.parse(json.get(textureField).getAsString());
                            requireAsset(projects, "assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png", id, missing);
                        }
                    }
                    if (json.has("description") && json.getAsJsonObject("description").has("translate")) {
                        String key = json.getAsJsonObject("description").get("translate").getAsString();
                        if (!lang.contains(key)) {
                            missing.add(id + ": translation " + key);
                        }
                    }
                }
            }
        }
        Assertions.assertTrue(found > 0, "no conduits found");
        Assertions.assertTrue(missing.isEmpty(), () -> "Conduit client resources missing:\n  " + String.join("\n  ", missing));
    }

    private static void requireAsset(List<Path> projects, String asset, String owner, List<String> missing) {
        for (Path project : projects) {
            for (String root : List.of("src/main/resources/", "src/generated/resources/")) {
                if (Files.isRegularFile(project.resolve(root + asset))) {
                    return;
                }
            }
        }
        missing.add(owner + ": " + asset);
    }

    /** key -> where it comes from. */
    private static Map<String, String> collectLangKeys() throws Exception {
        Map<String, String> keys = new TreeMap<>();
        for (Path file : javaFiles) {
            String name = file.getFileName().toString();
            boolean langClass = name.endsWith("Lang.java");
            if (!langClass && !Files.readString(file, StandardCharsets.UTF_8).contains("new EnumLangMap")) {
                continue;
            }
            Class<?> type = Class.forName(className(file));
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                String where = type.getSimpleName() + "." + field.getName();
                if (Component.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    if (field.get(null) instanceof Component component && component.getContents() instanceof TranslatableContents contents) {
                        keys.put(contents.getKey(), where);
                    }
                } else if (EnumLangMap.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    Map<?, ?> components = (Map<?, ?>) privateField(EnumLangMap.class, "components").get(field.get(null));
                    for (Object value : components.values()) {
                        if (((Component) value).getContents() instanceof TranslatableContents contents) {
                            keys.put(contents.getKey(), where);
                        }
                    }
                }
            }
        }
        return keys;
    }

    /** {@code gui.enderio.machine.foo.bar} -> {@code gui.enderio.machine}. */
    private static String ownedPrefix(String key) {
        String[] parts = key.split("\\.");
        return parts.length >= 4 ? parts[0] + "." + parts[1] + "." + parts[2] : key;
    }

    private static List<Field> staticFields(Class<?> type, Class<?> fieldType) {
        List<Field> fields = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && fieldType.isAssignableFrom(field.getType())) {
                field.setAccessible(true);
                fields.add(field);
            }
        }
        return fields;
    }

    private static Field privateField(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static String className(Path file) {
        String relative = projectDir.resolve("src/main/java").relativize(file).toString();
        return relative.substring(0, relative.length() - ".java".length()).replace('\\', '.').replace('/', '.');
    }

    private static String format(Map<String, String> keys) {
        return keys.entrySet().stream().map(e -> "  " + e.getKey() + " (" + e.getValue() + ")").collect(Collectors.joining("\n"));
    }
}
