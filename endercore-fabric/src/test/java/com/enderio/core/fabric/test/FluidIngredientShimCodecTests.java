package com.enderio.core.fabric.test;

import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.shim.neoforged.neoforge.fluids.crafting.CompoundFluidIngredient;
import com.enderio.core.shim.neoforged.neoforge.fluids.crafting.FluidIngredient;
import com.enderio.core.shim.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Fabric shim's fluid ingredient codecs read and write NeoForge's JSON:
 * <ul>
 *     <li>the shared fixtures in {@code endercore/src/test/resources/fluid_ingredient_compat.json}, which
 *     {@code :endercore}'s {@code FluidIngredientCompatTests} also checks against NeoForge's own codecs;</li>
 *     <li>every fluid ingredient in Ender IO's committed datagen output (generated on NeoForge).</li>
 * </ul>
 */
public class FluidIngredientShimCodecTests {
    /** Recipe types with a SizedFluidIngredient, and the JSON field it is in. */
    private static final List<String[]> RECIPE_FIELDS = List.of(
        new String[] { "enderio:vat_fermenting", "input" },
        new String[] { "enderio:tank", "fluid" });

    private static final Pattern ENDERIO_FLUID = Pattern.compile("\"enderio:fluid_[a-z_]+\"");

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @TestFactory
    public Stream<DynamicTest> sharedFixtures() throws IOException {
        RegistryOps<JsonElement> ops = ops();
        Path path = Path.of(System.getProperty("endercore.test.fluidIngredientFixtures"));
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonElement element : JsonParser.parseString(Files.readString(path)).getAsJsonArray()) {
            JsonObject fixture = element.getAsJsonObject();
            tests.add(DynamicTest.dynamicTest(fixture.get("name").getAsString(), () -> {
                var decoded = SizedFluidIngredient.CODEC.parse(ops, fixture.get("input"));
                if (fixture.has("error")) {
                    assertTrue(decoded.isError(), () -> "expected an error, got " + decoded);
                    return;
                }

                SizedFluidIngredient ingredient = decoded.getOrThrow();
                assertEquals(fixture.get("output"), SizedFluidIngredient.CODEC.encodeStart(ops, ingredient).getOrThrow());
            }));
        }

        return tests.stream();
    }

    @TestFactory
    public Stream<DynamicTest> enderIoDatagenOutput() throws IOException {
        RegistryOps<JsonElement> ops = ops();
        Path recipes = Path.of(System.getProperty("endercore.test.enderioRecipes"));
        List<DynamicTest> tests = new ArrayList<>();
        try (Stream<Path> files = Files.walk(recipes)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject recipe = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (String[] field : RECIPE_FIELDS) {
                    if (recipe.has("type") && recipe.get("type").getAsString().equals(field[0])) {
                        // Ender IO's own fluids are not registered here; the format check only needs a known id.
                        JsonElement json = JsonParser.parseString(ENDERIO_FLUID.matcher(recipe.get(field[1]).toString())
                            .replaceAll("\"minecraft:water\""));
                        tests.add(DynamicTest.dynamicTest(recipes.relativize(file).toString(), () -> {
                            SizedFluidIngredient ingredient = SizedFluidIngredient.CODEC.parse(ops, json).getOrThrow();
                            assertEquals(json, SizedFluidIngredient.CODEC.encodeStart(ops, ingredient).getOrThrow());
                        }));
                    }
                }
            }
        }

        assertTrue(tests.size() >= 20, "expected Ender IO's fermenting and tank recipes, found " + tests.size());
        return tests.stream();
    }

    @Test
    public void matching() {
        SizedFluidIngredient water = SizedFluidIngredient.of(Fluids.WATER, 500);
        assertTrue(water.test(new FluidStack(Fluids.WATER, 500)));
        assertTrue(water.test(new FluidStack(Fluids.FLOWING_WATER.getSource(), 1000)));
        assertFalse(water.test(new FluidStack(Fluids.WATER, 499)));
        assertFalse(water.test(new FluidStack(Fluids.LAVA, 1000)));

        FluidIngredient either = CompoundFluidIngredient.of(FluidIngredient.of(Fluids.WATER), FluidIngredient.of(Fluids.LAVA));
        assertTrue(either.test(new FluidStack(Fluids.LAVA, 1)));
        assertEquals(Set.of(Fluids.WATER, Fluids.LAVA), Set.copyOf(either.fluids().stream().map(h -> h.value()).toList()));
    }

    @Test
    public void streamCodecRoundTrip() {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        SizedFluidIngredient ingredient = new SizedFluidIngredient(
            CompoundFluidIngredient.of(FluidIngredient.of(Fluids.WATER), FluidIngredient.of(Fluids.LAVA)), 1234);
        SizedFluidIngredient.STREAM_CODEC.encode(buf, ingredient);
        assertEquals(ingredient, SizedFluidIngredient.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    /**
     * Registry ops over the built-in fluid registry, where every tag resolves (to an empty set): the codecs only need
     * the tag's name. Same as the NeoForge-side test.
     */
    private static RegistryOps<JsonElement> ops() {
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
