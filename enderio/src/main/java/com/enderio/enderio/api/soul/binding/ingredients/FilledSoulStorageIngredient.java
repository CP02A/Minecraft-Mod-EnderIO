package com.enderio.enderio.api.soul.binding.ingredients;

import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.core.Holder;
import com.enderio.enderio.api.soul.Soul;
import com.enderio.enderio.api.soul.SoulBoundUtils;
import com.enderio.enderio.foundation.util.EntityCaptureUtils;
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

import java.util.Optional;
import com.google.common.base.Suppliers;
import java.util.function.Supplier;
import java.util.stream.Stream;

public class FilledSoulStorageIngredient implements EnderIngredient {

    public static final MapCodec<FilledSoulStorageIngredient> CODEC = RecordCodecBuilder.mapCodec(
        inst -> inst.group(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(i -> i.item)).apply(inst, FilledSoulStorageIngredient::new));

    public static final EnderIngredientType<FilledSoulStorageIngredient> TYPE = EnderIngredientType.of(EnderIOAPI.rl("filled_soul_storage"), CODEC);

    private final Item item;
    // Built on first use: ingredients are decoded with recipes, before item components are bound.
    private final Supplier<ItemStack[]> examples = Suppliers.memoize(this::computeExamples);
    public static Ingredient of(ItemLike item) {
        return new FilledSoulStorageIngredient(item.asItem()).toVanilla();
    }

    public FilledSoulStorageIngredient(Item item) {
        this.item = item;
    }

    private ItemStack[] computeExamples() {
        // Pre-compute
        var defaultStack = item.getDefaultInstance();
        if (!SoulBoundUtils.canBindSoul(defaultStack)) {
            var errorStack = new ItemStack(Blocks.BARRIER);
            errorStack.set(DataComponents.CUSTOM_NAME, Component.literal("Item cannot be bound: " + defaultStack.getHoverName()));
            return new ItemStack[] {errorStack};
        } else {
            return EntityCaptureUtils.getCapturableEntityTypes().stream().map(entityType -> {
                var stack = item.getDefaultInstance();
                if (SoulBoundUtils.tryBindSoul(stack, Soul.of(entityType))) {
                    return Optional.of(stack);
                }

                return Optional.<ItemStack>empty();
            }).flatMap(Optional::stream).toArray(ItemStack[]::new);
        }
    }

    @Override
    public boolean test(ItemStack itemStack) {
        return itemStack.is(item) && SoulBoundUtils.isBound(itemStack);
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
