package com.enderio.enderio.content.tools.vials;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import com.enderio.core.common.transfer.ItemTransfer;
import net.minecraft.world.InteractionResult;
import com.enderio.core.common.capability.StrictFluidHandlerItemStack;
import com.enderio.core.common.item.ICustomCreativeTabEntries;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.tools.ToolsLang;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.foundation.util.ExperienceUtil;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.google.common.primitives.Ints;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IFluidHandlerItem;

import java.util.List;

@EventBusSubscriber
public class VoidVialItem extends Item implements ICustomCreativeTabEntries {

    public static final Identifier FILLED_MODEL_PROPERTY = EnderIO.rl("void_vial_filled");

    public static final ICapabilityProvider<ItemStack, ItemAccess, ResourceHandler<FluidResource>> FLUID_HANDLER_PROVIDER = (stack, access) -> new StrictFluidHandlerItemStack(
        EIODataComponents.ITEM_FLUID_CONTENT, access, Ints.saturatedCast(ExperienceUtil.getFluidFromLevel(10)), Tags.Fluids.EXPERIENCE);

    public VoidVialItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void addAdditionalCreativeTabEntries(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        var filledStack = new ItemStack(this);
        var fluidHandler = ItemTransfer.fluid(filledStack);
        fluidHandler.fill(new FluidStack(EIOFluids.XP_JUICE.source(), Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
        output.accept(filledStack);
    }

    public static boolean isFilled(ItemStack stack) {
        var fluidHandler = ItemTransfer.fluid(stack);
        return fluidHandler != null && !fluidHandler.getFluidInTank(0).isEmpty();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        IFluidHandlerItem capability = ItemTransfer.fluid(stack);
        if (capability == null || capability.getFluidInTank(0).getAmount() < ExperienceUtil.EXP_TO_FLUID) {
            return InteractionResult.FAIL;
        }

        player.startUsingItem(usedHand);
        return InteractionResult.CONSUME.heldItemTransformedTo(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        IFluidHandlerItem capability = ItemTransfer.fluid(stack);
        if (!(livingEntity instanceof Player player) || capability == null) {
            return stack;
        }

        int amount = capability.getFluidInTank(0).getAmount();
        if (amount < ExperienceUtil.EXP_TO_FLUID) {
            return stack;
        }

        FluidStack result = capability.drain((amount / ExperienceUtil.EXP_TO_FLUID) * ExperienceUtil.EXP_TO_FLUID, IFluidHandler.FluidAction.EXECUTE);
        player.giveExperiencePoints(result.getAmount() / ExperienceUtil.EXP_TO_FLUID);
        return stack;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isFilled(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        // Color from XP Juice texture
        return 0xFF66FF03;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        var fluidHandler = ItemTransfer.fluid(stack);
        if (fluidHandler != null) {
            return Math.round(fluidHandler.getFluidInTank(0).getAmount() * 13f / fluidHandler.getTankCapacity(0));
        }

        return 0;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFilled(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);

        tooltipComponents.accept(ToolsLang.VOID_VIAL_HINT);

        var tankCap = ItemTransfer.fluid(stack);
        if (tankCap != null) {
            FluidStack storedFluid = tankCap.getFluidInTank(0);
            int amount = tankCap.getFluidInTank(0).getAmount();
            int capacity = tankCap.getTankCapacity(0);

            if (amount > 0) {
                tooltipComponents.accept(TooltipUtil.styledWithArgs(EIOCommonLang.FLUID_TANK_TOOLTIP, amount, capacity, storedFluid.getHoverName()));

                var xp = ExperienceUtil.getLevelFromFluidWithLeftover(amount);
                tooltipComponents.accept(TooltipUtil.styledWithArgs(ToolsLang.VOID_VIAL_STORED_EXPERIENCE, xp.level(), xp.experience()));
            }
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return (int) (1.6F * 20.0F); // default food time
    }

    @SubscribeEvent
    public static void collectEXP(PlayerXpEvent.PickupXp event) {
        Player player = event.getEntity();

        ItemStack stack = player.getOffhandItem();
        if (!(stack.getItem() instanceof VoidVialItem)) {
            stack = player.getMainHandItem();
        }

        if (stack.getItem() instanceof VoidVialItem) {
            IFluidHandler cap = ItemTransfer.fluid(stack);
            if (cap != null && event.getOrb().getValue() > 0 && cap.getFluidInTank(0).getAmount() < cap.getTankCapacity(0)) {
                int orbFluidVolume = event.getOrb().getValue() * ExperienceUtil.EXP_TO_FLUID;

                int simulatedFilled = cap.fill(new FluidStack(EIOFluids.XP_JUICE.source(), orbFluidVolume), IFluidHandler.FluidAction.SIMULATE);

                // Ensure we're aligning to the EXP_TO_FLUID boundary
                int amountToFill = simulatedFilled - (simulatedFilled % ExperienceUtil.EXP_TO_FLUID);
                if (amountToFill <= 0) {
                    return;
                }

                cap.fill(new FluidStack(EIOFluids.XP_JUICE.source(), amountToFill), IFluidHandler.FluidAction.EXECUTE);

                int newOrbVolume = (orbFluidVolume - amountToFill);
                event.getOrb().setValue(newOrbVolume / ExperienceUtil.EXP_TO_FLUID);
            }
        }
    }
}
