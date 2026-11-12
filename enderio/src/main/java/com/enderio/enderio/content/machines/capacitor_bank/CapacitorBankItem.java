package com.enderio.enderio.content.machines.capacitor_bank;

import java.util.function.ToIntFunction;
import com.enderio.enderio.foundation.block.entity.multienergy.CapacityTier;
import com.enderio.enderio.init.EIODataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CapacitorBankItem extends BlockItem {

    public static final ToIntFunction<ItemStack> ENERGY_CAPACITY = stack -> ((CapacitorBankItem) stack.getItem()).tier.getStorageCapacity();

    private final CapacityTier tier;

    public CapacitorBankItem(CapacitorBankBlock block, Item.Properties properties) {
        super(block, properties);
        this.tier = block.getTier();
    }
}
