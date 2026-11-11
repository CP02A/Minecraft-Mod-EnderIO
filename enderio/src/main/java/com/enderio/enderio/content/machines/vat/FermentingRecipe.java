package com.enderio.enderio.content.machines.vat;

import net.minecraft.core.registries.BuiltInRegistries;
import com.enderio.core.common.recipes.OutputStack;
import com.enderio.enderio.foundation.MachineRecipe;
import com.enderio.enderio.foundation.datamap.VatReagent;
import com.enderio.enderio.init.EIORecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

public record FermentingRecipe(SizedFluidIngredient input, TagKey<Item> firstReagent, TagKey<Item> secondReagent,
        FluidStackTemplate result, int ticks) implements MachineRecipe<FermentingRecipe.Input> {

    // Recipes are decoded before components are bound, so they hold a FluidStackTemplate.
    public FermentingRecipe(SizedFluidIngredient input, TagKey<Item> firstReagent, TagKey<Item> secondReagent,
            FluidStack output, int ticks) {
        this(input, firstReagent, secondReagent, FluidStackTemplate.fromNonEmptyStack(output), ticks);
    }

    /** A new stack of the output. */
    public FluidStack output() {
        return result.create();
    }

    @Override
    public int getBaseEnergyCost() {
        return 0;
    }

    @Override
    public List<OutputStack> craft(Input input, RegistryAccess registryAccess) {
        ItemStack firstInput = input.getItem(0);
        ItemStack secondInput = input.getItem(1);

        // Build modifier, ensure we use the correct item for each reagent
        double modifier;
        if (firstInput.is(firstReagent) && secondInput.is(secondReagent)) {
            modifier = getModifier(firstInput, firstReagent);
            modifier *= getModifier(secondInput, secondReagent);
        } else {
            modifier = getModifier(secondInput, firstReagent);
            modifier *= getModifier(firstInput, secondReagent);
        }

        return List.of(OutputStack.of(result.apply((int) (result.amount() * modifier), net.minecraft.core.component.DataComponentPatch.EMPTY)));
    }

    @Override
    public List<OutputStack> getResultStacks(RegistryAccess registryAccess) {
        return List.of(OutputStack.of(output()));
    }

    @Override
    public boolean matches(Input input, Level level) {
        FluidStack inputTank = input.inputFluid();
        if (!this.input.test(inputTank) || inputTank.getAmount() < this.input.amount()) {
            return false;
        }

        ItemStack firstInput = input.getItem(0);
        ItemStack secondInput = input.getItem(1);

        // Order independent check
        return (firstInput.is(firstReagent) && secondInput.is(secondReagent)) ||
            (firstInput.is(secondReagent) && secondInput.is(firstReagent));
    }

        public List<Ingredient> getIngredients() {
        return List.of(
            Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(firstReagent)),
            Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(secondReagent)));
    }

    public static double getModifier(ItemStack stack, TagKey<Item> reagent) {
        var map = stack.typeHolder().getData(VatReagent.DATA_MAP);
        if (map != null) {
            return map.getOrDefault(reagent, 1D);
        }
        return 1;
    }

    @Override
    public RecipeSerializer<FermentingRecipe> getSerializer() {
        return EIORecipes.VAT_FERMENTING.serializer().get();
    }

    @Override
    public RecipeType<FermentingRecipe> getType() {
        return EIORecipes.VAT_FERMENTING.type().get();
    }

    public record Input(ItemStack firstReagent, ItemStack secondReagent, FluidStack inputFluid)
            implements RecipeInput {

        @Override
        public ItemStack getItem(int slotIndex) {
            return switch (slotIndex) {
            case 0 -> firstReagent;
            case 1 -> secondReagent;
            default -> throw new IllegalArgumentException("No item for index " + slotIndex);
            };
        }

        @Override
        public int size() {
            return 2;
        }
    }

    public static final class Serializer {
        private static final StreamCodec<ByteBuf, TagKey<Item>> ITEM_TAG_STREAM_CODEC = Identifier.STREAM_CODEC
                .map(loc -> TagKey.create(Registries.ITEM, loc), TagKey::location);

        // TODO: 1.21.11: Rename left and right to first and second
        public static final MapCodec<FermentingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SizedFluidIngredient.CODEC.fieldOf("input").forGetter(FermentingRecipe::input),
                TagKey.codec(Registries.ITEM).fieldOf("left_reagent").forGetter(FermentingRecipe::firstReagent),
                TagKey.codec(Registries.ITEM).fieldOf("right_reagent").forGetter(FermentingRecipe::secondReagent),
                FluidStackTemplate.CODEC.fieldOf("output").forGetter(FermentingRecipe::result),
                Codec.INT.fieldOf("ticks").forGetter(FermentingRecipe::ticks)).apply(instance, FermentingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, FermentingRecipe> STREAM_CODEC = StreamCodec.composite(
                SizedFluidIngredient.STREAM_CODEC, FermentingRecipe::input, ITEM_TAG_STREAM_CODEC,
                FermentingRecipe::firstReagent, ITEM_TAG_STREAM_CODEC, FermentingRecipe::secondReagent,
                FluidStackTemplate.STREAM_CODEC, FermentingRecipe::result, ByteBufCodecs.INT, FermentingRecipe::ticks,
                FermentingRecipe::new);
    }
}
