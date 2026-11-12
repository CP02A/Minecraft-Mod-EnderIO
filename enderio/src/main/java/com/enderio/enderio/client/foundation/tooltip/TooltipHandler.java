package com.enderio.enderio.client.foundation.tooltip;

import net.minecraft.client.Minecraft;
import com.enderio.core.client.item.AdvancedTooltipProvider;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.capacitor.CapacitorData;
import com.enderio.enderio.api.capacitor.CapacitorModifier;
import com.enderio.enderio.api.components.GrindingBallData;
import com.enderio.enderio.content.capacitors.CapacitorLang;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import com.enderio.enderio.init.EIODataComponents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class TooltipHandler {

    public static void register() {
        ClientServices.CLIENT.onItemTooltip(TooltipHandler::addAdvancedTooltips);
    }

    private static void addAdvancedTooltips(ItemStack forItem, Item.TooltipContext context, @Nullable Player player,
            List<Component> tooltip) {
        boolean advanced = Minecraft.getInstance().hasShiftDown();

        // Misc tooltips.
        addCapacitorTooltips(forItem, tooltip, context.registries());
        addGrindingBallTooltips(forItem, tooltip, advanced);
        addSoulBindableTooltips(forItem, tooltip, advanced);

        // Advanced tooltip system
        getAdvancedProvider(forItem.getItem()).ifPresent(
                provider -> addAdvancedTooltips(provider, forItem, player, tooltip, advanced));
    }

    // region Configurable items (datapackable or otherwise)

    private static void addCapacitorTooltips(ItemStack itemStack, List<Component> components, @Nullable HolderLookup.Provider registries) {
        CapacitorData capacitorData;
        var capacitorExtension = EnderIOCapabilities.CAPACITOR_EXTENSION.find(itemStack, null);
        if (capacitorExtension != null) {
            capacitorData = capacitorExtension.getCapacitorData(itemStack, registries);
        } else {
            capacitorData = itemStack.get(EIODataComponents.CAPACITOR_DATA);
        }

        if (capacitorData != null) {
            NumberFormat fmt = NumberFormat.getInstance(Locale.ENGLISH);
            components
                    .add(TooltipUtil.styledWithArgs(CapacitorLang.CAPACITOR_TOOLTIP_BASE, fmt.format(capacitorData.base())));

            for (Map.Entry<CapacitorModifier, Float> modifier : capacitorData.modifiers().entrySet()) {
                components.add(TooltipUtil.styledWithArgs(
                        Component.translatable(modifier.getKey().modifierId.toLanguageKey() + ".tooltip"),
                        fmt.format(modifier.getValue())));
            }
        }
    }

    private static void addGrindingBallTooltips(ItemStack itemStack, List<Component> components, boolean showAdvanced) {
        GrindingBallData data = GrindingBallData.DATA_MAP_TYPE.get(itemStack.typeHolder());
        if (data != null) {
            components.add(TooltipUtil.styledWithArgs(EIOCommonLang.GRINDINGBALL_MAIN_OUTPUT, (int) (data.outputMultiplier() * 100)));
            components.add(TooltipUtil.styledWithArgs(EIOCommonLang.GRINDINGBALL_BONUS_OUTPUT, (int) (data.bonusMultiplier() * 100)));
            components.add(TooltipUtil.styledWithArgs(EIOCommonLang.GRINDINGBALL_POWER_USE, (int) (data.powerUse() * 100)));
        }
    }

    // endregion

    // region Soul Storage

    private static void addSoulBindableTooltips(ItemStack itemStack, List<Component> components, boolean showAdvanced) {
        var soulBindable = EnderIOCapabilities.SOUL_BINDABLE_ITEM.find(itemStack, null);
        if (soulBindable != null && soulBindable.canBind()) {
            var soul = soulBindable.getBoundSoul();

            if (soul.hasEntity()) {
                components.add(TooltipUtil.styledWithArgs(EIOCommonLang.BOUND_SOUL, soul.entityType().getDescription()));
            } else {
                components.add(TooltipUtil.style(EIOCommonLang.TOOLTIP_NO_SOULBOUND));
            }
        }
    }

    // endregion

    // region Advanced Tooltips

    private static Optional<AdvancedTooltipProvider> getAdvancedProvider(Item item) {
        if (item instanceof AdvancedTooltipProvider provider) {
            return Optional.of(provider);
        }

        if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof AdvancedTooltipProvider provider) {
            return Optional.of(provider);
        }

        return Optional.empty();
    }

    private static void addAdvancedTooltips(AdvancedTooltipProvider tooltipProvider, ItemStack itemstack,
            @Nullable Player player, List<Component> components, boolean showAdvanced) {
        tooltipProvider.addCommonTooltips(itemstack, player, components);
        if (showAdvanced) {
            tooltipProvider.addDetailedTooltips(itemstack, player, components);
        } else {
            tooltipProvider.addBasicTooltips(itemstack, player, components);
            if (hasDetailedTooltip(tooltipProvider, itemstack, player)) {
                addShowDetailsTooltip(components);
            }
        }
    }

    // endregion

    private static void addShowDetailsTooltip(List<Component> components) {
        if (!components.contains(EIOCommonLang.SHOW_DETAIL_TOOLTIP)) {
            components.add(EIOCommonLang.SHOW_DETAIL_TOOLTIP);
        }
    }

    private static boolean hasDetailedTooltip(AdvancedTooltipProvider tooltipProvider, ItemStack stack,
            @Nullable Player player) {
        List<Component> tooltips = new ArrayList<>();
        tooltipProvider.addDetailedTooltips(stack, player, tooltips);
        return !tooltips.isEmpty();
    }
}
