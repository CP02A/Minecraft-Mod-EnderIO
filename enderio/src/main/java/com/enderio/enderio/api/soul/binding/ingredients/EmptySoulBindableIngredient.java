package com.enderio.enderio.api.soul.binding.ingredients;

import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.core.Holder;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.api.soul.SoulBoundUtils;
import com.enderio.enderio.api.soul.storage.SoulHandler;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import com.enderio.enderio.api.EnderIOAPI;

import com.google.common.base.Suppliers;
import java.util.function.Supplier;
import java.util.stream.Stream;

public class EmptySoulBindableIngredient implements EnderIngredient {

    public static final MapCodec<EmptySoulBindableIngredient> CODEC = RecordCodecBuilder
            .mapCodec(inst -> inst.group(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(i -> i.item))
                    .apply(inst, EmptySoulBindableIngredient::new));

    public static final EnderIngredientType<EmptySoulBindableIngredient> TYPE = EnderIngredientType.of(EnderIOAPI.rl("empty_soul_storage"), CODEC);

    private final Item item;
    // Built on first use: ingredients are decoded with recipes, before item components are bound.
    private final Supplier<ItemStack> examples = Suppliers.memoize(this::computeExamples);
    public static Ingredient of(ItemLike item) {
        return new EmptySoulBindableIngredient(item.asItem()).toVanilla();
    }

    public EmptySoulBindableIngredient(Item item) {
        this.item = item;
    }

    private ItemStack computeExamples() {
        // Attempt to get the unbound item.
        var stack = item.getDefaultInstance();
        if (!SoulBoundUtils.canBindSoul(stack)) {
            SoulHandler soulHandler = EnderIOCapabilities.SOUL_HANDLER_ITEM.find(stack, null);
            if (soulHandler != null && soulHandler.tryInsertSoul(Soul.EMPTY, true)) { //Can't bind a soul, but can store one
                return stack;
            }
            ItemStack errorStack = new ItemStack(Blocks.BARRIER);
            errorStack.set(DataComponents.CUSTOM_NAME, Component.literal("Item cannot be bound: " + stack.getHoverName()));
            return errorStack;
        } else if (SoulBoundUtils.tryBindSoul(stack, Soul.EMPTY)) {
            return stack;
        } else {
            ItemStack errorStack = new ItemStack(Blocks.BARRIER);
            errorStack.set(DataComponents.CUSTOM_NAME, Component.literal("Unable to empty binding of " + stack.getHoverName()));
            return errorStack;
        }
    }

    @Override
    public boolean test(ItemStack itemStack) {
        return itemStack.is(item) && !SoulBoundUtils.isBound(itemStack);
    }

    /**
     * @return the example stacks shown for this ingredient.
     */
    public Stream<ItemStack> getItems() {
        return Stream.of(examples.get());
    }

    @Override
    public Stream<Holder<Item>> items() {
        return Stream.of(item.builtInRegistryHolder());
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
