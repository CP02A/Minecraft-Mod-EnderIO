package com.enderio.enderio.api.conduits;

import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Item;
import com.enderio.enderio.api.EnderIODataComponents;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOItems;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import com.enderio.enderio.api.EnderIOAPI;
import org.jetbrains.annotations.ApiStatus;

import java.util.stream.Stream;

@ApiStatus.AvailableSince("8.0.5")
@ApiStatus.Experimental
public class ConduitIngredient implements EnderIngredient {

    public static final MapCodec<ConduitIngredient> CODEC = RecordCodecBuilder.mapCodec(
            builder -> builder.group(Conduit.CODEC.fieldOf("conduit_type").forGetter(ConduitIngredient::conduit))
                    .apply(builder, ConduitIngredient::new));

    public static final EnderIngredientType<ConduitIngredient> TYPE = EnderIngredientType.of(EnderIOAPI.rl("conduit"), CODEC);

    private final Holder<Conduit<?, ?>> conduit;

    private ConduitIngredient(Holder<Conduit<?, ?>> conduit) {
        this.conduit = conduit;
    }

    public static Ingredient of(Holder<Conduit<?, ?>> conduit) {
        return new ConduitIngredient(conduit).toVanilla();
    }

    public Holder<Conduit<?, ?>> conduit() {
        return conduit;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (!stack.is(EIOBlocks.CONDUIT_BUNDLE.asItem())) {
            return false;
        }

        if (!stack.has(EnderIODataComponents.CONDUIT)) {
            return false;
        }

        Holder<Conduit<?, ?>> conduit = stack.get(EnderIODataComponents.CONDUIT);
        if (conduit == null) {
            return false;
        }
        return this.conduit.is(conduit);
    }

    /**
     * @return the example stacks shown for this ingredient.
     */
    public Stream<ItemStack> getItems() {
        return Stream.of(ConduitBlockItem.getStackFor(conduit, 1));
    }

    @Override
    public Stream<Holder<Item>> items() {
        // No stacks here: ingredients are decoded with recipes, before item components are bound.
        return Stream.of(EIOItems.CONDUIT.get().builtInRegistryHolder());
    }

    @Override
    public SlotDisplay display() {
        return new SlotDisplay.Composite(getItems()
            .filter(stack -> !stack.isEmpty())
            .map(stack -> (SlotDisplay) new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(stack)))
            .toList());
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public EnderIngredientType<?> type() {
        return TYPE;
    }
}
