package com.enderio.core.fluid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reference side of the fluid ingredient JSON compatibility check: NeoForge's own {@link SizedFluidIngredient}
 * codec against {@code fluid_ingredient_compat.json}. The Fabric shim runs the same fixtures
 * ({@code endercore-fabric} test {@code FluidIngredientShimCodecTests}), so both loaders read and write the same JSON.
 */
public class FluidIngredientCompatTests {

    @TestFactory
    public Stream<DynamicTest> neoForgeCodecMatchesFixtures() {
        RegistryOps<JsonElement> ops = ops();
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonElement element : fixtures()) {
            JsonObject fixture = element.getAsJsonObject();
            tests.add(DynamicTest.dynamicTest(fixture.get("name").getAsString(), () -> {
                var decoded = SizedFluidIngredient.CODEC.parse(ops, fixture.get("input"));
                if (fixture.has("error")) {
                    assertTrue(decoded.isError(), () -> "expected an error, got " + decoded);
                    return;
                }

                var ingredient = decoded.getOrThrow();
                JsonElement encoded = SizedFluidIngredient.CODEC.encodeStart(ops, ingredient).getOrThrow();
                assertEquals(fixture.get("output"), encoded);
            }));
        }

        return tests.stream();
    }

    static JsonArray fixtures() {
        var stream = Objects.requireNonNull(FluidIngredientCompatTests.class.getResourceAsStream("/fluid_ingredient_compat.json"));
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
    }

    /**
     * Registry ops over the built-in fluid registry, where every tag resolves (to an empty set): the codecs only need
     * the tag's name.
     */
    static RegistryOps<JsonElement> ops() {
        HolderLookup.RegistryLookup<Fluid> fluids = new HolderLookup.RegistryLookup.Delegate<>() {
            @Override
            public HolderLookup.RegistryLookup<Fluid> parent() {
                return BuiltInRegistries.FLUID;
            }

            @Override
            public Optional<HolderSet.Named<Fluid>> get(TagKey<Fluid> id) {
                return Optional.of(HolderSet.emptyNamed(this, id));
            }

            @Override
            public boolean canSerialize(HolderOwner<Fluid> owner) {
                return owner == this || parent().canSerialize(owner);
            }
        };
        return RegistryOps.create(JsonOps.INSTANCE, HolderLookup.Provider.create(Stream.of(fluids)));
    }
}
