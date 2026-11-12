package com.enderio.core.common.recipes;

import com.enderio.core.platform.Services;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.stream.Stream;

/**
 * A loader-neutral custom item ingredient. Wrap it with {@link #toVanilla()} to use it wherever vanilla expects an
 * {@link Ingredient}; its {@link #type()} must be registered with {@code Services.INGREDIENTS.register(...)}.
 * <p>
 * Same contract as NeoForge's {@code ICustomIngredient} (NeoForge wraps it in one) and Fabric's
 * {@code CustomIngredient} ({@code requiresTesting() == !isSimple()}). In JSON it is written as on NeoForge:
 * {@code {"neoforge:ingredient_type": "<type id>", ...fields of the type's codec}}, on both loaders.
 */
public interface EnderIngredient {

    /**
     * @return whether the stack matches.
     */
    boolean test(ItemStack stack);

    /**
     * @return every item that can match. Ingredients are decoded with recipes, before item components are bound, so
     *         this must not create stacks.
     */
    Stream<Holder<Item>> items();

    /**
     * @return true if {@link #test} only depends on the item (not on components or count), so callers may match by
     *         {@link #items()} alone.
     */
    boolean isSimple();

    EnderIngredientType<?> type();

    /**
     * @return what recipe viewers and the recipe book show.
     */
    default SlotDisplay display() {
        return new SlotDisplay.Composite(items().map(EnderIngredient::displayForSingleItem).toList());
    }

    /**
     * Vanilla's {@code Ingredient#displayForSingleItem} (public only on NeoForge): the item, with its crafting
     * remainder if it has one.
     */
    static SlotDisplay displayForSingleItem(Holder<Item> item) {
        SlotDisplay input = new SlotDisplay.ItemSlotDisplay(item);
        ItemStackTemplate remainder = item.value().getCraftingRemainder();
        return remainder != null ? new SlotDisplay.WithRemainder(input, new SlotDisplay.ItemStackSlotDisplay(remainder))
            : input;
    }

    /**
     * @return a vanilla ingredient that delegates to this one.
     */
    default Ingredient toVanilla() {
        return Services.INGREDIENTS.toVanilla(this);
    }
}
