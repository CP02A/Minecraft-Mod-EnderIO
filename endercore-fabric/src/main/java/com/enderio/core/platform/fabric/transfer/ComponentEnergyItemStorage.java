package com.enderio.core.platform.fabric.transfer;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import team.reborn.energy.api.EnergyStorage;

/**
 * Team Reborn Energy storage for one item whose energy is an integer data component (what
 * {@code PlatformTransfer#exposeItemEnergy} exposes; NeoForge: {@code ItemAccessEnergyHandler}). Insert and extract
 * are limited only by the capacity. Changes exchange one item in the context for a copy with the new value.
 */
public final class ComponentEnergyItemStorage implements EnergyStorage {
    private final ContainerItemContext context;
    private final DataComponentType<Integer> component;
    private final int capacity;

    public ComponentEnergyItemStorage(ContainerItemContext context, DataComponentType<Integer> component, int capacity) {
        this.context = context;
        this.component = component;
        this.capacity = capacity;
    }

    @Override
    public long insert(long maxAmount, TransactionContext transaction) {
        int stored = stored();
        int inserted = (int) Math.min(maxAmount, Math.max(0, capacity - stored));
        return inserted > 0 && exchange(stored + inserted, transaction) ? inserted : 0;
    }

    @Override
    public long extract(long maxAmount, TransactionContext transaction) {
        int stored = stored();
        int extracted = (int) Math.min(maxAmount, stored);
        return extracted > 0 && exchange(stored - extracted, transaction) ? extracted : 0;
    }

    @Override
    public long getAmount() {
        return stored();
    }

    @Override
    public long getCapacity() {
        return capacity;
    }

    private int stored() {
        if (context.getAmount() <= 0) {
            return 0;
        }

        return Math.max(0, context.getItemVariant().getComponents().getOrDefault(component, 0));
    }

    private boolean exchange(int newValue, TransactionContext transaction) {
        ItemStack stack = context.getItemVariant().toStack();
        stack.set(component, newValue);
        return context.exchange(ItemVariant.of(stack), 1, transaction) == 1;
    }
}
