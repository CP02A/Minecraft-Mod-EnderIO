package com.enderio.core.common.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * Captures and restores the state of a handler, so changes can be rolled back when a transaction is aborted.
 *
 * @param <S> the snapshot type. Snapshots must be independent copies, unaffected by later changes to the handler.
 */
public interface StateSnapshotter<S> {
    S createSnapshot();

    void revertToSnapshot(S snapshot);

    /**
     * For views that hold no state of their own, e.g. pass-through handlers that forward to other handlers which are
     * journaled themselves.
     */
    StateSnapshotter<Boolean> STATELESS = new StateSnapshotter<>() {
        @Override
        public Boolean createSnapshot() {
            return Boolean.TRUE;
        }

        @Override
        public void revertToSnapshot(Boolean snapshot) {
        }
    };

    /**
     * Snapshots every slot of a modifiable item handler.
     */
    static StateSnapshotter<ItemStack[]> of(IItemHandlerModifiable handler) {
        return new StateSnapshotter<>() {
            @Override
            public ItemStack[] createSnapshot() {
                var copy = new ItemStack[handler.getSlots()];
                for (int i = 0; i < copy.length; i++) {
                    copy[i] = handler.getStackInSlot(i).copy();
                }

                return copy;
            }

            @Override
            public void revertToSnapshot(ItemStack[] snapshot) {
                for (int i = 0; i < snapshot.length; i++) {
                    if (!ItemStack.matches(handler.getStackInSlot(i), snapshot[i])) {
                        handler.setStackInSlot(i, snapshot[i]);
                    }
                }
            }
        };
    }

    /**
     * Snapshots the stored energy of an {@link EnergyStorage}.
     */
    static StateSnapshotter<Integer> of(EnergyStorage storage) {
        return new StateSnapshotter<>() {
            @Override
            public Integer createSnapshot() {
                return storage.energy;
            }

            @Override
            public void revertToSnapshot(Integer snapshot) {
                storage.energy = snapshot;
            }
        };
    }
}
