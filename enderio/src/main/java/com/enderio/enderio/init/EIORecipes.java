package com.enderio.enderio.init;

import com.enderio.core.common.recipes.RecipeLookup;
import com.enderio.core.common.recipes.RecipeTypeSerializerPair;
import com.enderio.core.common.recipes.WrappedShapedRecipe;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.enchanter.EnchanterRecipe;
import com.enderio.enderio.content.fire_crafting.FireCraftingRecipe;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.content.machines.obelisks.weather.WeatherChangeRecipe;
import com.enderio.enderio.content.machines.painting.PaintingRecipe;
import com.enderio.enderio.content.machines.sag_mill.SagMillingRecipe;
import com.enderio.enderio.content.machines.slicer.SlicingRecipe;
import com.enderio.enderio.content.machines.soul_binder.SoulBindingRecipe;
import com.enderio.enderio.content.machines.vat.FermentingRecipe;
import com.enderio.enderio.content.storage.fluid_tank.TankRecipe;
import com.enderio.enderio.foundation.soul.ShapedEntityStorageRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.function.Supplier;

public class EIORecipes {

    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE,
            EnderIO.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister
            .create(Registries.RECIPE_SERIALIZER, EnderIO.MOD_ID);

    public static final RecipeTypeSerializerPair<FireCraftingRecipe> FIRE_CRAFTING = register(
        "fire_crafting", () -> new RecipeSerializer<>(FireCraftingRecipe.Serializer.CODEC, FireCraftingRecipe.Serializer.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedEntityStorageRecipe>> SHAPED_ENTITY_STORAGE = RECIPE_SERIALIZERS
        .register("shaped_entity_storage",
            () -> WrappedShapedRecipe.serializer(ShapedEntityStorageRecipe::new));

    public static final RecipeTypeSerializerPair<EnchanterRecipe> ENCHANTING = register(
            "enchanting", () -> new RecipeSerializer<>(EnchanterRecipe.Serializer.CODEC, EnchanterRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<AlloySmeltingRecipe> ALLOY_SMELTING = register(
            "alloy_smelting", () -> new RecipeSerializer<>(AlloySmeltingRecipe.Serializer.CODEC, AlloySmeltingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<SagMillingRecipe> SAG_MILLING = register(
            "sag_milling", () -> new RecipeSerializer<>(SagMillingRecipe.Serializer.CODEC, SagMillingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<SlicingRecipe> SLICING = register("slicing",
            () -> new RecipeSerializer<>(SlicingRecipe.Serializer.CODEC, SlicingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<SoulBindingRecipe> SOUL_BINDING = register(
            "soul_binding", () -> new RecipeSerializer<>(SoulBindingRecipe.Serializer.CODEC, SoulBindingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<TankRecipe> TANK = register("tank",
            () -> new RecipeSerializer<>(TankRecipe.Serializer.CODEC, TankRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<PaintingRecipe> PAINTING = register(
            "painting", () -> new RecipeSerializer<>(PaintingRecipe.Serializer.CODEC, PaintingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<FermentingRecipe> VAT_FERMENTING = register(
            "vat_fermenting", () -> new RecipeSerializer<>(FermentingRecipe.Serializer.CODEC, FermentingRecipe.Serializer.STREAM_CODEC));
    public static final RecipeTypeSerializerPair<WeatherChangeRecipe> WEATHER_CHANGE = register(
            "weather_change", () -> new RecipeSerializer<>(WeatherChangeRecipe.Serializer.CODEC, WeatherChangeRecipe.Serializer.STREAM_CODEC));

    private static <R extends Recipe<?>> RecipeTypeSerializerPair<R> register(String name,
            Supplier<RecipeSerializer<R>> serializerFactory) {
        var type = RECIPE_TYPES.<RecipeType<R>>register(name, () -> RecipeType.simple(EnderIO.rl(name)));
        var serializer = RECIPE_SERIALIZERS.register(name, serializerFactory);
        return new RecipeTypeSerializerPair<>(type, serializer);
    }

    public static void register(IEventBus bus) {
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);

        // Clients no longer receive recipes by default. Machine GUIs and JEI need ours.
        bus.addListener(FMLCommonSetupEvent.class, event -> RecipeLookup.syncToClients(
            RECIPE_TYPES.getEntries().stream().map(DeferredHolder::get).toArray(RecipeType<?>[]::new)));
    }
}
