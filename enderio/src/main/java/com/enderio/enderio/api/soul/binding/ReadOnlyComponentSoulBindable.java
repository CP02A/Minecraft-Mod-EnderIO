package com.enderio.enderio.api.soul.binding;

import com.enderio.enderio.api.soul.Soul;
import net.minecraft.core.component.DataComponentType;
import com.enderio.enderio.api.MutableComponentAccess;
import net.minecraft.world.item.ItemStack;

public class ReadOnlyComponentSoulBindable implements SoulBindable {

    protected final MutableComponentAccess parent;
    protected final DataComponentType<Soul> componentType;

    public ReadOnlyComponentSoulBindable(ItemStack stack, DataComponentType<Soul> componentType) {
        this(MutableComponentAccess.of(stack), componentType);
    }

    public ReadOnlyComponentSoulBindable(MutableComponentAccess parent, DataComponentType<Soul> componentType) {
        this.parent = parent;
        this.componentType = componentType;
    }

    @Override
    public Soul getBoundSoul() {
        return parent.getOrDefault(componentType, Soul.EMPTY);
    }

    @Override
    public boolean canBind() {
        return false;
    }

    @Override
    public boolean isSoulValid(Soul soul) {
        return false;
    }

    @Override
    public void bindSoul(Soul newSoul) {
        throw new UnsupportedOperationException("Cannot rebind this item.");
    }
}
