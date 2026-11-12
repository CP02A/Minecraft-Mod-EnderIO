package com.enderio.enderio.compat.almostunified;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * enderio-fabric stand-in for the Almost Unified integration (excluded; no 26.3 build for any loader, also stubbed on
 * NeoForge). Same signatures as the shared class.
 */
public final class AlmostUnifiedCompat {
    private AlmostUnifiedCompat() {
    }

    public static boolean isLoaded() {
        return false;
    }

    public static @Nullable Item getTagTargetItem(TagKey<Item> tag) {
        return null;
    }
}
