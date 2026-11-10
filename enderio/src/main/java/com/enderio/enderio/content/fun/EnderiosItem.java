package com.enderio.enderio.content.fun;

import com.enderio.core.common.util.TeleportUtils;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.config.base.BaseConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Calendar;

public class EnderiosItem extends Item {
    public static final Identifier INVERTED_PROPERTY = EnderIO.rl("enderios_inverted");

    private static final FoodProperties PROPERTIES = new FoodProperties.Builder()
        .nutrition(10)
        .saturationModifier(0.8f)
        .build();

    public EnderiosItem(Properties properties) {
        super(properties.food(PROPERTIES).usingConvertsTo(Items.BOWL));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entityLiving) {
        ItemStack itemStack = super.finishUsingItem(stack, level, entityLiving);
        if (entityLiving.getRandom().nextFloat() < BaseConfig.COMMON.ITEMS.ENDERIOS_CHANCE.get()) {
            TeleportUtils.randomTeleport(entityLiving, BaseConfig.COMMON.ITEMS.ENDERIOS_RANGE.get());
        }
        return itemStack;
    }

    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        super.onCraftedBy(stack, player);
        Level level = player.level();
        if (player.getUUID().hashCode() == -1435081874 || isSpecialDay()) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("SOIREDNE"));
        }
    }
    private static boolean isSpecialDay() {
        if (Calendar.getInstance().get(Calendar.MONTH) != Calendar.APRIL)
            return false;
        return Calendar.getInstance().get(Calendar.DAY_OF_MONTH) == 1;
    }
}
