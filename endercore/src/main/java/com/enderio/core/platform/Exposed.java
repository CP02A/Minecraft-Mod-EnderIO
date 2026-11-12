package com.enderio.core.platform;

import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.common.transfer.IItemHandlerModifiable;
import com.enderio.core.common.transfer.StateSnapshotter;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A handler exposed to other mods together with the state behind it, which the loader adapter snapshots to roll
 * back aborted transactions. See {@code NeoForgeTransferAdapters} for why the state object must be stable: pass the same
 * object for every view of the same state, typically its owner.
 *
 * @param view    the handler other mods interact with; may restrict access (e.g. per-side IO rules).
 * @param state   the state snapshotter, or null when {@code backing} is set.
 * @param backing for item views over a plain inventory: the inventory, snapshotted directly.
 */
public record Exposed<H>(H view, @Nullable StateSnapshotter<?> state, @Nullable IItemHandlerModifiable backing) {

    public Exposed {
        Objects.requireNonNull(view, "view");
        if ((state == null) == (backing == null)) {
            throw new IllegalArgumentException("Exactly one of state and backing must be set");
        }
    }

    public static <H> Exposed<H> of(H view, StateSnapshotter<?> state) {
        return new Exposed<>(view, state, null);
    }

    /**
     * @return null if {@code view} is null, for providers that expose nothing on some sides.
     */
    @Nullable
    public static <H> Exposed<H> ofNullable(@Nullable H view, StateSnapshotter<?> state) {
        return view != null ? of(view, state) : null;
    }

    public static Exposed<IItemHandler> items(IItemHandler view, IItemHandlerModifiable backing) {
        return new Exposed<>(view, null, backing);
    }

    public static Exposed<IItemHandler> items(IItemHandlerModifiable inventory) {
        return items(inventory, inventory);
    }
}
