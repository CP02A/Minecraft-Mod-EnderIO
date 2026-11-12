package com.enderio.enderio.compat.jade;

import com.enderio.enderio.api.EnderIOCapabilities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/** Server half of the soul bound tooltip: sends the bound soul of a soul bindable block to the client. */
public enum SoulBoundDataProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    static final String KEY = "enderio_soulbound";

    @Override
    public Identifier getUid() {
        return EIOJadePlugin.SOUL_BOUND_COMPONENT;
    }

    @Override
    public void appendServerData(CompoundTag compoundTag, BlockAccessor blockAccessor) {
        var soulBindable = EnderIOCapabilities.SOUL_BINDABLE_BLOCK.find(blockAccessor.getLevel(), blockAccessor.getPosition(), null);
        if (soulBindable != null && soulBindable.hasSoul()) {
            compoundTag.putString(KEY, soulBindable.getBoundSoul().entityTypeId().toString());
        }
    }
}
