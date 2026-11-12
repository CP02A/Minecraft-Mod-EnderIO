package com.enderio.enderio.gametests;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Fabric stand-in for the NeoForge test mod class of the same name (which sets up NeoForge's testframework and is
 * not copied): the test content the shared game tests reference. Registered by
 * {@code EnderIOFabricGameTestMod#onInitialize}.
 */
public final class EnderIOTests {
    public static final String MOD_ID = "enderio_tests";

    public static final DataComponentType<Integer> TEST_NUMBER = DataComponentType.<Integer>builder()
        .persistent(Codec.INT)
        .build();

    private EnderIOTests() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "test_number"),
            TEST_NUMBER);
    }
}
