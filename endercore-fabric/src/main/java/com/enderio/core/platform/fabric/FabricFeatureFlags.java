package com.enderio.core.platform.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlagRegistry;
import net.minecraft.world.flag.FeatureFlags;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom feature flags on Fabric, NeoForge's way. NeoForge reads a mod's {@code featureFlags} file (declared in
 * {@code neoforge.mods.toml}, format {@code {"flags": ["modid:name", ...]}}) and adds the flags to vanilla's
 * {@code main} universe before {@code FeatureFlags.REGISTRY} is built. Fabric API has nothing like it, so
 * endercore-fabric does the same from {@code FeatureFlagsMixin}: a mod declares the same file in its
 * {@code fabric.mod.json}:
 *
 * <pre>{@code "custom": { "endercore:feature_flags": "META-INF/feature_flags.json" }}</pre>
 *
 * The flags then behave as on NeoForge: off unless a pack that requests them ({@code pack.mcmeta}
 * {@code features.enabled}) is selected when the world is created, and stored by id in the world's
 * {@code enabled_features}, so a world keeps its enabled experiments when it moves between NeoForge and Fabric.
 * Flags are created in mod id order, so their bit positions are the same on server and client (the network and the
 * save format use the ids anyway).
 */
@ApiStatus.Internal
public final class FabricFeatureFlags {
    /** The {@code fabric.mod.json} custom value naming a mod's feature flag file. */
    public static final String CUSTOM_KEY = "endercore:feature_flags";

    private static final Map<Identifier, FeatureFlag> FLAGS = new LinkedHashMap<>();

    private FabricFeatureFlags() {
    }

    /**
     * A custom feature flag (NeoForge: {@code FeatureFlags.REGISTRY.getFlag(id)}, which vanilla does not have).
     *
     * @throws IllegalStateException if no mod declares it
     */
    public static FeatureFlag get(Identifier id) {
        FeatureFlags.REGISTRY.allFlags(); // loads FeatureFlags, which creates the flags
        FeatureFlag flag = FLAGS.get(id);
        if (flag == null) {
            throw new IllegalStateException("Feature flag " + id + " is not declared by any mod (" + CUSTOM_KEY + ")");
        }

        return flag;
    }

    /** Called by {@code FeatureFlagsMixin} right before vanilla builds {@code FeatureFlags.REGISTRY}. */
    public static void loadModdedFlags(FeatureFlagRegistry.Builder builder) {
        List<ModContainer> mods = FabricLoader.getInstance().getAllMods().stream()
            .filter(mod -> mod.getMetadata().containsCustomValue(CUSTOM_KEY))
            .sorted(Comparator.comparing(mod -> mod.getMetadata().getId()))
            .toList();
        for (ModContainer mod : mods) {
            for (Identifier flag : readFlags(mod)) {
                FLAGS.put(flag, builder.create(flag));
            }
        }
    }

    /** The flags a mod declares (validated as NeoForge does: the mod's own namespace only). */
    static List<Identifier> readFlags(ModContainer mod) {
        String modId = mod.getMetadata().getId();
        CustomValue value = mod.getMetadata().getCustomValue(CUSTOM_KEY);
        if (value.getType() != CustomValue.CvType.STRING) {
            throw new IllegalStateException(modId + ": " + CUSTOM_KEY + " must name a file, like neoforge.mods.toml's "
                + "featureFlags");
        }

        String file = value.getAsString();
        Path path = mod.findPath(file)
            .orElseThrow(() -> new IllegalStateException(modId + ": feature flag file " + file + " not found"));
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            return json.getAsJsonArray("flags").asList().stream()
                .map(JsonElement::getAsString)
                .map(Identifier::parse)
                .peek(flag -> {
                    if (!flag.getNamespace().equals(modId)) {
                        throw new IllegalStateException(
                            modId + ": cannot add new flags to foreign namespaces: " + flag);
                    }
                })
                .toList();
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException(modId + ": could not read feature flag file " + file, e);
        }
    }
}
