package com.enderio.enderio.content.tools;

import net.minecraft.world.level.material.Fluid;
import java.util.function.Predicate;
import com.enderio.core.common.transfer.ItemTransfer;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.platform.EnderIOServices;
import net.minecraft.network.chat.Component;
import com.enderio.enderio.config.base.BaseConfig;
import com.enderio.enderio.foundation.tag.EIOTags;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class LevitationStaffItem extends PoweredToggledItem {

    public static final int FLUID_CAPACITY = 1000;
    public static final Predicate<Fluid> VALID_FLUID = fluid -> fluid.is(EIOTags.Fluids.STAFF_OF_LEVITY_FUEL);

    public LevitationStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    protected int getEnergyUse() {
        return BaseConfig.COMMON.ITEMS.LEVITATION_STAFF_ENERGY_USE.get();
    }

    @Override
    public int getMaxEnergy() {
        return BaseConfig.COMMON.ITEMS.LEVITATION_STAFF_MAX_ENERGY.get();
    }

    @Override
    protected boolean hasCharge(ItemStack stack) {
        if (!super.hasCharge(stack)) {
            return false;
        }

        var fluidHandler = ItemTransfer.fluid(stack);
        if (fluidHandler != null) {
            // TODO: Config for consumption amount
            return !fluidHandler.drain(1, IFluidHandler.FluidAction.SIMULATE).isEmpty();
        }

        return false;
    }

    @Override
    protected void consumeCharge(ItemStack stack) {
        super.consumeCharge(stack);

        var fluidHandler = ItemTransfer.fluid(stack);
        if (fluidHandler != null) {
            // TODO: Config for consumption amount
            fluidHandler.drain(1, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Override
    protected void setFullCharge(ItemStack stack) {
        super.setFullCharge(stack);

        var fluidHandler = ItemTransfer.fluid(stack);
        if (fluidHandler != null) {
            stack.set(EIODataComponents.ITEM_FLUID_CONTENT, SimpleFluidContent.copyOf(new FluidStack(EIOFluids.VAPOR_OF_LEVITY.source(), fluidHandler.getTankCapacity(0))));
        }
    }

    /** Energy (from the base class), then the fuel: the fluid bar alone does not say how much is left. */
    @Override
    public void addCommonTooltips(ItemStack itemStack, @Nullable Player player, List<Component> tooltips) {
        super.addCommonTooltips(itemStack, player, tooltips);

        FluidStack fluid = itemStack.getOrDefault(EIODataComponents.ITEM_FLUID_CONTENT, SimpleFluidContent.EMPTY).copy();
        Fluid shown = fluid.isEmpty() ? EIOFluids.VAPOR_OF_LEVITY.source().get() : fluid.getFluid();
        tooltips.add(TooltipUtil.styledWithArgs(EIOCommonLang.FLUID_TANK_TOOLTIP, fluid.getAmount(), FLUID_CAPACITY,
            EnderIOServices.EXTENSIONS.getFluidDescription(shown).getString()));
    }

    @Override
    protected void onTickWhenActive(Player player, ItemStack stack, Level level, Entity entity,
            @Nullable EquipmentSlot slot) {
        player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 1));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() != newStack.getItem();
    }
}
