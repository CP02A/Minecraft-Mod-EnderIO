package com.enderio.enderio.foundation.sound;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.SoundType;

public class EIOSoundTypes {
    // SoundEvents.EMPTY is a vanilla constant, so the sounds need no deferred lookup (was DeferredSoundType).
    public static final SoundType EMPTY = new SoundType(1.0F, 1.0F, SoundEvents.EMPTY, SoundEvents.EMPTY, SoundEvents.EMPTY, SoundEvents.EMPTY, SoundEvents.EMPTY);
}
