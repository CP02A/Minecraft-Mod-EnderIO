package com.enderio.enderio.content.machines.painting;

import com.enderio.core.common.recipes.OutputStack;
import com.enderio.enderio.config.machines.MachinesConfig;
import com.enderio.enderio.content.paint.BlockPaintData;
import com.enderio.enderio.foundation.MachineRecipe;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIORecipes;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public record PaintingRecipe(Ingredient input, ItemStackTemplate result) implements MachineRecipe<PaintingRecipe.Input> {
    // Recipes are decoded before item components are bound, so they hold an ItemStackTemplate.
    public PaintingRecipe(Ingredient input, ItemStack output) {
        this(input, ItemStackTemplate.fromNonEmptyStack(output));
    }

    /** A new stack of the output. */
    public ItemStack output() {
        return result.create();
    }


        public List<Ingredient> getIngredients() {
        return List.of( input);
    }

    @Override
    public boolean matches(Input recipeInput, Level level) {
        return input.test(recipeInput.getItem(0)) && !recipeInput.getItem(1).isEmpty();
    }

    @Override
    public int getBaseEnergyCost() {
        return MachinesConfig.COMMON.ENERGY.PAINTING_MACHINE_ENERGY_COST.get();
    }

    @Override
    public List<OutputStack> craft(Input recipeInput, RegistryAccess registryAccess) {
        List<OutputStack> outputs = new ArrayList<>();
        ItemStack outputStack = result.create();

        var paintItem = recipeInput.getItem(1);
        if (!(paintItem.getItem() instanceof BlockItem blockItem)) {
            throw new IllegalStateException("The item must be a block item.");
        }

        var paintBlock = blockItem.getBlock();
        outputStack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(paintBlock));

        outputs.add(OutputStack.of(outputStack));
        return outputs;
    }

    @Override
    public List<OutputStack> getResultStacks(RegistryAccess registryAccess) {
        return List.of(OutputStack.of(result.create()));
    }

    @Override
    public ItemStack assemble(Input recipeInput) {
        return null;
    }

    
    public ItemStack getResultItem(HolderLookup.Provider lookupProvider) {
        return result.create();
    }

    @Override
    public RecipeSerializer<PaintingRecipe> getSerializer() {
        return EIORecipes.PAINTING.serializer().get();
    }

    @Override
    public RecipeType<PaintingRecipe> getType() {
        return EIORecipes.PAINTING.type().get();
    }

    public record Input(ItemStack template, ItemStack paint) implements RecipeInput {

        @Override
        public ItemStack getItem(int slotIndex) {
            return switch (slotIndex) {
            case 0 -> template;
            case 1 -> paint;
            default -> throw new IllegalArgumentException("No item for index " + slotIndex);
            };
        }

        @Override
        public int size() {
            return 2;
        }
    }

    public static final class Serializer {

        public static final MapCodec<PaintingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(Ingredient.CODEC.fieldOf("input").forGetter(PaintingRecipe::input),
                        ItemStackTemplate.CODEC.fieldOf("output").forGetter(PaintingRecipe::result))
                .apply(instance, PaintingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, PaintingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, PaintingRecipe::input, ItemStackTemplate.STREAM_CODEC, PaintingRecipe::result,
                PaintingRecipe::new);
    }
}
