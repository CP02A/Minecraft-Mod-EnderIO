package com.enderio.enderio.foundation.task;

import net.minecraft.nbt.CompoundTag;
import com.enderio.core.common.util.INBTSerializable;

public interface MachineTask extends INBTSerializable<CompoundTag> {
    void tick();

    float getProgress();

    boolean isCompleted();
}
