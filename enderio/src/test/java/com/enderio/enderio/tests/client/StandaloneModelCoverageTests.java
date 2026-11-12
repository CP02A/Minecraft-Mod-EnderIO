package com.enderio.enderio.tests.client;

import com.enderio.core.platform.client.StandaloneModel;
import com.enderio.enderio.client.content.tools.GliderModels;
import com.enderio.enderio.content.tools.hang_glider.HangGliderItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Standalone models (loaded by id, not referenced by a block state or item definition) fail silently when the file
 * is missing: the hang glider was invisible from 1.21.1 until 26.3 because {@code models/enderio_glider/*} never
 * existed. This test collects every standalone model id the registration code produces and checks the files.
 * <p>
 * Collection is generic: every class in {@code src/main/java} that mentions {@code StandaloneModel} is loaded, each
 * static method taking only a {@link StandaloneModel.Registrar} (the callbacks given to
 * {@code PlatformClient#onRegisterStandaloneModels}, e.g. {@code EnderIOClient#registerStandaloneModels},
 * {@code GliderModels#register}, {@code ConduitAdditionalModels#registerModels}) is run with a recording registrar, and
 * static {@link StandaloneModel} fields (also inside static maps and collections) are added. A new standalone model
 * registered the same way is covered without changing this test.
 * <p>
 * Each model must exist in {@code src/main/resources} or {@code src/generated/resources} ({@code minecraft:} parents
 * and textures in the Minecraft jar in {@code build/moddev/artifacts}), and must parse as a block model whose parent chain has at least one element, whose
 * faces all resolve to a texture, and whose textures exist.
 */
public class StandaloneModelCoverageTests {

    private static Path projectDir;
    private static List<Path> resourceRoots;
    private static Map<Identifier, String> registeredBy;
    // The Minecraft jar with the client assets (vanilla parents and textures), as used by checkClientSources.
    private static ZipFile minecraftJar;

    @BeforeAll
    static void collect() throws Exception {
        projectDir = Path.of(System.getProperty("enderio.projectDir", System.getProperty("user.dir")));
        resourceRoots = List.of(projectDir.resolve("src/main/resources"), projectDir.resolve("src/generated/resources"));
        registeredBy = new TreeMap<>();
        try (Stream<Path> jars = Files.list(projectDir.resolve("build/moddev/artifacts"))) {
            Path jar = jars.filter(p -> p.getFileName().toString().matches("minecraft-patched-[^-]+\\.jar")).findFirst()
                    .orElseThrow(() -> new IllegalStateException("no Minecraft jar in build/moddev/artifacts"));
            minecraftJar = new ZipFile(jar.toFile());
        }

        List<Path> javaFiles;
        try (Stream<Path> files = Files.walk(projectDir.resolve("src/main/java"))) {
            javaFiles = files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        for (Path file : javaFiles) {
            if (!Files.readString(file, StandardCharsets.UTF_8).contains("StandaloneModel")) {
                continue;
            }
            Class<?> type = Class.forName(className(file));
            for (Method method : type.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == StandaloneModel.Registrar.class) {
                    method.setAccessible(true);
                    String source = type.getSimpleName() + "#" + method.getName();
                    method.invoke(null, (StandaloneModel.Registrar) model -> registeredBy.putIfAbsent(model.modelId(), source));
                }
            }
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    addModels(field.get(null), type.getSimpleName() + "." + field.getName());
                }
            }
        }
    }

    @AfterAll
    static void close() throws IOException {
        if (minecraftJar != null) {
            minecraftJar.close();
        }
    }

    private static void addModels(Object value, String source) {
        if (value instanceof StandaloneModel<?> model) {
            registeredBy.putIfAbsent(model.modelId(), source);
        } else if (value instanceof Map<?, ?> map) {
            map.values().forEach(v -> addModels(v, source));
        } else if (value instanceof Iterable<?> iterable && !(value instanceof Path)) {
            iterable.forEach(v -> addModels(v, source));
        }
    }

    @Test
    public void everyGliderItemHasAStandaloneModel() {
        List<Item> gliders = BuiltInRegistries.ITEM.stream().filter(item -> item instanceof HangGliderItem).toList();
        Assertions.assertFalse(gliders.isEmpty(), "no HangGliderItem registered");
        for (Item glider : gliders) {
            Identifier modelId = GliderModels.modelId(glider);
            Assertions.assertTrue(registeredBy.containsKey(modelId),
                () -> "GliderModels does not register " + modelId + " for " + BuiltInRegistries.ITEM.getKey(glider)
                        + "; registered: " + registeredBy.keySet());
        }
    }

    @Test
    public void standaloneModelsExistAndHaveGeometry() throws IOException {
        Assertions.assertTrue(registeredBy.size() > 3, () -> "too few standalone models found: " + registeredBy);
        System.out.println("[StandaloneModelCoverageTests] " + registeredBy.size() + " standalone models: " + registeredBy);

        List<String> problems = new ArrayList<>();
        for (var entry : registeredBy.entrySet()) {
            List<String> modelProblems = checkModel(entry.getKey());
            for (String problem : modelProblems) {
                problems.add(entry.getKey() + " (" + entry.getValue() + "): " + problem);
            }
        }
        Assertions.assertTrue(problems.isEmpty(), () -> "Broken standalone models (add or fix the model, usually in "
                + "EIOModelProvider, and run :enderio:runClientData):\n  " + String.join("\n  ", problems));
    }

    private static List<String> checkModel(Identifier modelId) throws IOException {
        List<String> problems = new ArrayList<>();
        Map<String, String> textures = new HashMap<>();
        int elementCount = 0;
        boolean elementsFound = false;
        List<JsonObject> faces = new ArrayList<>();
        Set<Identifier> seen = new TreeSet<>();

        Identifier current = modelId;
        while (current != null) {
            if (!seen.add(current)) {
                problems.add("parent loop at " + current);
                break;
            }
            String json = read(current, "models", ".json");
            if (json == null) {
                problems.add(current.equals(modelId) ? "model file missing: " + describe(current, "models", ".json")
                        : "parent model missing: " + current);
                break;
            }
            JsonObject model;
            try {
                model = JsonParser.parseString(json).getAsJsonObject();
            } catch (RuntimeException e) {
                problems.add("not valid JSON (" + current + "): " + e.getMessage());
                break;
            }
            if (model.has("textures")) {
                for (var texture : model.getAsJsonObject("textures").entrySet()) {
                    textures.putIfAbsent(texture.getKey(), textureId(texture.getValue()));
                }
            }
            if (!elementsFound && model.has("elements")) {
                // The nearest model in the chain that declares elements wins, as in vanilla.
                elementsFound = true;
                for (JsonElement element : model.getAsJsonArray("elements")) {
                    elementCount++;
                    JsonObject elementFaces = element.getAsJsonObject().getAsJsonObject("faces");
                    if (elementFaces == null || elementFaces.isEmpty()) {
                        problems.add("element without faces in " + current);
                        continue;
                    }
                    elementFaces.entrySet().forEach(face -> faces.add(face.getValue().getAsJsonObject()));
                }
            }
            current = model.has("parent") ? Identifier.parse(model.get("parent").getAsString()) : null;
        }
        if (!problems.isEmpty()) {
            return problems;
        }

        if (elementCount == 0) {
            problems.add("no elements (nothing would be drawn)");
        }
        Set<String> referenced = new TreeSet<>();
        for (JsonObject face : faces) {
            String texture = face.has("texture") ? face.get("texture").getAsString() : null;
            if (texture == null) {
                problems.add("face without texture");
                continue;
            }
            String resolved = resolve(texture, textures);
            if (resolved == null) {
                problems.add("face texture " + texture + " is not defined");
            } else {
                referenced.add(resolved);
            }
        }
        if (textures.containsKey("particle")) {
            String particle = resolve("#particle", textures);
            if (particle != null) {
                referenced.add(particle);
            }
        }
        for (String texture : referenced) {
            Identifier id = Identifier.parse(texture);
            if (read(id, "textures", ".png") == null) {
                problems.add("texture missing: " + describe(id, "textures", ".png"));
            }
        }
        return problems;
    }

    private static String textureId(JsonElement value) {
        // A texture is either "ns:path"/"#ref" or {"sprite": "ns:path", "force_translucent": ...}.
        return value.isJsonObject() ? value.getAsJsonObject().get("sprite").getAsString() : value.getAsString();
    }

    private static String resolve(String texture, Map<String, String> textures) {
        String current = texture;
        for (int i = 0; i < 16 && current != null && current.startsWith("#"); i++) {
            current = textures.get(current.substring(1));
        }
        return current == null || current.startsWith("#") ? null : current;
    }

    /** Reads {@code assets/<ns>/<kind>/<path><ext>} from the source resources, or for other namespaces the classpath. */
    private static String read(Identifier id, String kind, String extension) throws IOException {
        String relative = "assets/" + id.getNamespace() + "/" + kind + "/" + id.getPath() + extension;
        for (Path root : resourceRoots) {
            Path file = root.resolve(relative);
            if (Files.isRegularFile(file)) {
                return extension.equals(".json") ? Files.readString(file, StandardCharsets.UTF_8) : "";
            }
        }
        if (id.getNamespace().equals("enderio") || minecraftJar == null) {
            return null;
        }
        ZipEntry entry = minecraftJar.getEntry(relative);
        if (entry == null) {
            return null;
        }
        try (InputStream in = minecraftJar.getInputStream(entry)) {
            return extension.equals(".json") ? new String(in.readAllBytes(), StandardCharsets.UTF_8) : "";
        }
    }

    private static String describe(Identifier id, String kind, String extension) {
        return "assets/" + id.getNamespace() + "/" + kind + "/" + id.getPath() + extension;
    }

    private static String className(Path file) {
        String relative = projectDir.resolve("src/main/java").relativize(file).toString();
        return relative.substring(0, relative.length() - ".java".length()).replace('\\', '.').replace('/', '.');
    }
}
