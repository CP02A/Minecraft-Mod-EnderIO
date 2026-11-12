package com.enderio.core.platform.fabric.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.Identifier;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The key naming a custom block state model type differs between the loaders: NeoForge reads {@code "type"}, Fabric's
 * model loading API {@code "fabric:type"}. The blockstate files are shared (generated on NeoForge), so on Fabric
 * endercore renames {@code "type"} to {@code "fabric:type"} in variants whose type was registered through
 * {@code PlatformClient#registerBlockStateModelType}, right after the blockstate JSON is parsed
 * ({@code BlockStateModelLoaderMixin}). Variants of other types, and other mods' files, are left alone.
 */
public final class BlockStateTypeKeys {
    static final String NEOFORGE_KEY = "type";
    static final String FABRIC_KEY = "fabric:type";

    private static final Set<Identifier> TYPES = ConcurrentHashMap.newKeySet();

    private BlockStateTypeKeys() {
    }

    static void register(Identifier type) {
        TYPES.add(type);
    }

    /**
     * Renames the type key of registered types in place ({@code "variants"} and {@code "multipart"} {@code "apply"}
     * entries, single variants or weighted lists).
     *
     * @return {@code json}.
     */
    public static JsonElement toFabric(JsonElement json) {
        return toFabric(json, TYPES);
    }

    public static JsonElement toFabric(JsonElement json, Set<Identifier> types) {
        if (types.isEmpty() || !(json instanceof JsonObject root)) {
            return json;
        }

        if (root.get("variants") instanceof JsonObject variants) {
            for (var entry : variants.entrySet()) {
                renameIn(entry.getValue(), types);
            }
        }

        if (root.get("multipart") instanceof JsonArray parts) {
            for (JsonElement part : parts) {
                if (part instanceof JsonObject partObject) {
                    renameIn(partObject.get("apply"), types);
                }
            }
        }
        return json;
    }

    private static void renameIn(JsonElement variantOrList, Set<Identifier> types) {
        if (variantOrList instanceof JsonArray list) {
            for (JsonElement element : list) {
                renameIn(element, types);
            }
        } else if (variantOrList instanceof JsonObject variant && !variant.has(FABRIC_KEY)
            && variant.get(NEOFORGE_KEY) instanceof JsonPrimitive type && type.isString()) {
            Identifier id = Identifier.tryParse(type.getAsString());
            if (id != null && types.contains(id)) {
                variant.remove(NEOFORGE_KEY);
                variant.add(FABRIC_KEY, type);
            }
        }
    }
}
