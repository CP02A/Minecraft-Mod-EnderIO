package com.enderio.core.common.transfer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.enderio.core.common.util.INBTSerializable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

/**
 * A basic {@link IItemHandlerModifiable} backed by a list of stacks.
 * <p>
 * Serialises to the same {@code Items: [{Slot, ...stack}]} layout used by Ender IO on 1.21.1.
 */
public class ItemStackHandler implements IItemHandlerModifiable, ValueIOSerializable, INBTSerializable<CompoundTag> {
    public static final String ITEMS_KEY = "Items";
    public static final String SIZE_KEY = "Size";

    protected record SlotStack(int slot, ItemStack stack) {
        public static final Codec<SlotStack> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("Slot").forGetter(SlotStack::slot),
            ItemStack.MAP_CODEC.forGetter(SlotStack::stack)
        ).apply(instance, SlotStack::new));
    }

    protected NonNullList<ItemStack> stacks;

    public ItemStackHandler() {
        this(1);
    }

    public ItemStackHandler(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public ItemStackHandler(NonNullList<ItemStack> stacks) {
        this.stacks = stacks;
    }

    public void setSize(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    @Override
    public int getSlots() {
        return stacks.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        validateSlotIndex(slot);
        return stacks.get(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        validateSlotIndex(slot);
        stacks.set(slot, stack);
        onContentsChanged(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }

        if (!isItemValid(slot, stack)) {
            return stack;
        }

        validateSlotIndex(slot);
        ItemStack existing = stacks.get(slot);
        int limit = getStackLimit(slot, stack);

        if (!existing.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(stack, existing)) {
                return stack;
            }

            limit -= existing.getCount();
        }

        if (limit <= 0) {
            return stack;
        }

        boolean reachedLimit = stack.getCount() > limit;
        if (!simulate) {
            if (existing.isEmpty()) {
                stacks.set(slot, reachedLimit ? stack.copyWithCount(limit) : stack.copy());
            } else {
                existing.grow(reachedLimit ? limit : stack.getCount());
            }

            onContentsChanged(slot);
        }

        return reachedLimit ? stack.copyWithCount(stack.getCount() - limit) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount == 0) {
            return ItemStack.EMPTY;
        }

        validateSlotIndex(slot);
        ItemStack existing = stacks.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int toExtract = Math.min(amount, existing.getMaxStackSize());
        if (existing.getCount() <= toExtract) {
            if (!simulate) {
                stacks.set(slot, ItemStack.EMPTY);
                onContentsChanged(slot);
                return existing;
            }

            return existing.copy();
        }

        if (!simulate) {
            stacks.set(slot, existing.copyWithCount(existing.getCount() - toExtract));
            onContentsChanged(slot);
        }

        return existing.copyWithCount(toExtract);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    protected int getStackLimit(int slot, ItemStack stack) {
        return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    @Override
    public void serialize(ValueOutput output) {
        var list = output.list(ITEMS_KEY, SlotStack.CODEC);
        for (int i = 0; i < stacks.size(); i++) {
            if (!stacks.get(i).isEmpty()) {
                list.add(new SlotStack(i, stacks.get(i)));
            }
        }

        output.putInt(SIZE_KEY, stacks.size());
    }

    @Override
    public void deserialize(ValueInput input) {
        setSize(input.getIntOr(SIZE_KEY, stacks.size()));
        input.listOrEmpty(ITEMS_KEY, SlotStack.CODEC).forEach(slotStack -> {
            if (slotStack.slot() >= 0 && slotStack.slot() < stacks.size()) {
                stacks.set(slotStack.slot(), slotStack.stack());
            }
        });

        onLoad();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var ops = provider.createSerializationContext(NbtOps.INSTANCE);
        ListTag items = new ListTag();
        for (int i = 0; i < stacks.size(); i++) {
            if (!stacks.get(i).isEmpty()) {
                SlotStack.CODEC.encodeStart(ops, new SlotStack(i, stacks.get(i))).ifSuccess(items::add);
            }
        }

        CompoundTag tag = new CompoundTag();
        tag.put(ITEMS_KEY, items);
        tag.putInt(SIZE_KEY, stacks.size());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        setSize(tag.getIntOr(SIZE_KEY, stacks.size()));
        readItems(provider, tag);
        onLoad();
    }

    /**
     * Read the stacks from a tag written by {@link #serializeNBT}, ignoring entries outside of this inventory.
     */
    protected void readItems(HolderLookup.Provider provider, CompoundTag tag) {
        var ops = provider.createSerializationContext(NbtOps.INSTANCE);
        for (Tag entry : tag.getListOrEmpty(ITEMS_KEY)) {
            SlotStack.CODEC.parse(ops, entry).ifSuccess(slotStack -> {
                if (slotStack.slot() >= 0 && slotStack.slot() < stacks.size()) {
                    stacks.set(slotStack.slot(), slotStack.stack());
                }
            });
        }
    }

    protected void validateSlotIndex(int slot) {
        if (slot < 0 || slot >= stacks.size()) {
            throw new IndexOutOfBoundsException("Slot " + slot + " not in valid range - [0," + stacks.size() + ")");
        }
    }

    protected void onLoad() {
    }

    protected void onContentsChanged(int slot) {
    }
}
