package com.enderio.enderio.compat.almostunified;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

// TODO(26.3): Almost Unified has no 26.3 release yet. Restore the integration once it does.
public class AlmostUnifiedCompat {
    public static boolean isLoaded() {
        return false;
    }

    public static @Nullable Item getTagTargetItem(TagKey<Item> tag) {
        return null;
    }
}
