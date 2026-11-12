package com.enderio.enderio.mixin;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.config.machines.MachinesConfig;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.init.EIORecipes;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Converts every vanilla smelting recipe into an alloy smelting recipe.
 * In 26.3 recipes live in a reloadable registry and {@link RecipeMap#create} builds the server-side lookup maps from it,
 * so the converted recipes are added there (they are not registry entries).
 */
@Mixin(RecipeMap.class)
public abstract class RecipeMapMixin {

    @Unique
    private static final Logger ENDERIO$LOGGER = LogUtils.getLogger();

    @Inject(method = "create", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMultimap$Builder;build()Lcom/google/common/collect/ImmutableMultimap;"))
    private static void enderio$addConvertedSmeltingRecipes(HolderLookup<Recipe<?>> recipes,
            CallbackInfoReturnable<RecipeMap> cir,
            @Local(ordinal = 0) ImmutableMultimap.Builder<RecipeType<?>, RecipeHolder<?>> byType,
            @Local(ordinal = 0) ImmutableMap.Builder<ResourceKey<Recipe<?>>, RecipeHolder<?>> byKey) {
        // The lookup may already hold converted recipes: on Fabric the client builds its map of synced recipes with
        // RecipeMap.create too, and those include the server's converted recipes (and the smelting recipes, if their
        // serializer is synced). A datapack may also define the id. Adding a key twice makes byKey.build() throw.
        Set<ResourceKey<Recipe<?>>> existing = recipes.listElements().map(Holder.Reference::key).collect(Collectors.toSet());
        recipes.listElements().forEach(recipe -> {
            if (recipe.value() instanceof SmeltingRecipe smeltingRecipe) {
                enderio$convertSmeltingRecipe(recipe.key().identifier(), smeltingRecipe).ifPresent(convertedHolder -> {
                    if (existing.add(convertedHolder.id())) {
                        byType.put(EIORecipes.ALLOY_SMELTING.type().get(), convertedHolder);
                        byKey.put(convertedHolder.id(), convertedHolder);
                    }
                });
            }
        });
    }

    /**
     * The id a smelting recipe's alloy smelting copy gets.
     */
    @Unique
    private static Identifier enderio$convertedId(Identifier originalId) {
        return EnderIO.rl("smelting/" + originalId.getNamespace() + "/" + originalId.getPath());
    }

    @Unique
    private static Optional<RecipeHolder<AlloySmeltingRecipe>> enderio$convertSmeltingRecipe(Identifier originalId,
            SmeltingRecipe smeltingRecipe) {
        // The recipe map is built before item components are bound: keep the result as a template.
        ItemStackTemplate result = ((SingleItemRecipeAccessor) smeltingRecipe).enderio$getResult();

        if (result == null || result.count() <= 0 || result.item().value() == Items.AIR) {
            ENDERIO$LOGGER.warn(
                    "[EnderIO] Unable to inherit the cooking recipe with ID: {}. Reason: The result item is empty.",
                    originalId);
            return Optional.empty();
        }

        SizedIngredient input = new SizedIngredient(smeltingRecipe.input(), 1);
        int energy = MachinesConfig.COMMON.ENERGY.ALLOY_SMELTER_VANILLA_ITEM_ENERGY.get();
        AlloySmeltingRecipe recipe = new AlloySmeltingRecipe(List.of(input), result, energy,
                smeltingRecipe.experience(), true);

        Identifier id = enderio$convertedId(originalId);
        return Optional.of(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe));
    }
}
