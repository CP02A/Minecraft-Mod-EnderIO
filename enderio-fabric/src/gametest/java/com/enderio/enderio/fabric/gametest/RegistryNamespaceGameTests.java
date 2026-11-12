package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.api.EnderIORegistries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Isolation rule 3: Ender IO registers nothing under a shared namespace. Every entry of every registry (static and
 * the server's dynamic ones) whose value is an Ender IO class must use one of Ender IO's namespaces; every registry
 * Ender IO creates must too; and the namespaces the Fabric port must never use do not appear on any of them.
 */
public class RegistryNamespaceGameTests {
    private static final Set<String> FORBIDDEN = Set.of("minecraft", "c", "neoforge", "forge", "fabric");
    private static final Set<String> OWN = Set.of("enderio", "endercore");
    private static final Set<String> TEST_NAMESPACES = Set.of("enderio_test");

    private static boolean isOurs(Object value) {
        return value != null && value.getClass().getName().startsWith("com.enderio.")
            && !value.getClass().getName().startsWith("com.enderio.enderio.fabric.gametest.");
    }

    @GameTest
    public void enderIOEntriesUseOwnNamespaces(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int checked = 0;

        for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
            checked += check(registry, problems);
        }

        RegistryAccess access = helper.getLevel().registryAccess();
        for (var entry : access.registries().toList()) {
            checked += check(entry.value(), problems);
        }

        // Registries Ender IO creates.
        for (var key : List.of(EnderIORegistries.Keys.CONDUIT, EnderIORegistries.Keys.CONDUIT_TYPE,
            EnderIORegistries.Keys.CONDUIT_DATA_TYPE, EnderIORegistries.Keys.TRAVEL_TARGET_TYPES)) {
            checkId("registry", key.identifier(), problems);
        }

        // Custom ingredient serializers (Fabric API registry, not a vanilla one).
        for (String name : List.of("empty_soul_storage", "filled_soul_storage", "any_soul_storage", "conduit")) {
            Identifier id = Identifier.fromNamespaceAndPath("enderio", name);
            if (CustomIngredientSerializer.get(id) == null) {
                problems.add("custom ingredient serializer " + id + " is not registered");
            }
        }

        if (checked == 0) {
            throw helper.assertionException("No Ender IO registry entries found");
        }

        if (!problems.isEmpty()) {
            throw helper.assertionException(problems.size() + " registry namespace problems: " + problems);
        }

        helper.succeed();
    }

    private static <T> int check(Registry<T> registry, List<String> problems) {
        int checked = 0;
        for (var entry : registry.entrySet()) {
            // Test data of the shared game tests (e.g. the conduit enderio_test:revived_conduit) is not Ender IO's.
            if (TEST_NAMESPACES.contains(entry.getKey().identifier().getNamespace())) {
                continue;
            }

            if (isOurs(entry.getValue())) {
                checked++;
                checkId(registry.key().identifier() + " entry", entry.getKey().identifier(), problems);
            }
        }

        return checked;
    }

    private static void checkId(String what, Identifier id, List<String> problems) {
        if (FORBIDDEN.contains(id.getNamespace()) || !OWN.contains(id.getNamespace())) {
            problems.add(what + " " + id);
        }
    }
}
