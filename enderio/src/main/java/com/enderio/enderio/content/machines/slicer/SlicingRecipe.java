package com.enderio.enderio.content.machines.slicer;

import com.enderio.core.common.recipes.OutputStack;
import com.enderio.enderio.foundation.MachineRecipe;
import com.enderio.enderio.foundation.util.ValidatingListCodec;
import com.enderio.enderio.init.EIORecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

public record SlicingRecipe(ItemStackTemplate result, List<Ingredient> inputs, int energy)
        implements MachineRecipe<SlicingRecipe.Input> {
    // Recipes are decoded before item components are bound, so they hold an ItemStackTemplate.
    public SlicingRecipe(ItemStack output, List<Ingredient> inputs, int energy) {
        this(ItemStackTemplate.fromNonEmptyStack(output), inputs, energy);
    }

    /** A new stack of the output. */
    public ItemStack output() {
        return result.create();
    }


    @Override
    public int getBaseEnergyCost() {
        return energy;
    }

    @Override
    public List<OutputStack> craft(Input recipeInput, RegistryAccess registryAccess) {
        return getResultStacks(registryAccess);
    }

    @Override
    public List<OutputStack> getResultStacks(RegistryAccess registryAccess) {
        return List.of(OutputStack.of(result.create()));
    }

        public List<Ingredient> getIngredients() {
        return List.of( inputs.toArray(new Ingredient[0]));
    }

    @Override
    public boolean matches(Input recipeInput, Level level) {
        for (int i = 0; i < inputs.size(); i++) {
            if (!inputs.get(i).test(recipeInput.getItem(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public RecipeSerializer<SlicingRecipe> getSerializer() {
        return EIORecipes.SLICING.serializer().get();
    }

    @Override
    public RecipeType<SlicingRecipe> getType() {
        return EIORecipes.SLICING.type().get();
    }

    public record Input(List<ItemStack> inputs) implements RecipeInput {

        @Override
        public ItemStack getItem(int slotIndex) {
            if (slotIndex >= inputs.size()) {
                throw new IllegalArgumentException("No item for index " + slotIndex);
            }

            return inputs.get(slotIndex);
        }

        @Override
        public int size() {
            return inputs.size();
        }
    }

    public static final class Serializer {
        public static final MapCodec<SlicingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(ItemStackTemplate.CODEC.fieldOf("output").forGetter(SlicingRecipe::result),
                        new ValidatingListCodec<>(Ingredient.CODEC.listOf(), 6).fieldOf("inputs")
                                .forGetter(SlicingRecipe::inputs),
                        Codec.INT.fieldOf("energy").forGetter(SlicingRecipe::energy))
                .apply(instance, SlicingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, SlicingRecipe> STREAM_CODEC = StreamCodec.composite(
                ItemStackTemplate.STREAM_CODEC, SlicingRecipe::result,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), SlicingRecipe::inputs, ByteBufCodecs.INT,
                SlicingRecipe::energy, SlicingRecipe::new);
    }
}
