package com.enderio.enderio.init;

import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.content.cold_fire.ColdFireIgniter;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankItem;
import com.enderio.enderio.content.tools.vials.VoidVialItem;
import com.enderio.enderio.content.conduits.facades.ComponentBackedConduitFacadeProvider;
import com.enderio.enderio.content.filters.AbstractFilterItem;
import com.enderio.enderio.content.filters.fluid.EnderFluidFilterItem;
import com.enderio.enderio.content.filters.item.general.EnderItemFilterItem;
import com.enderio.enderio.content.filters.item.limited.LimitedItemFilterItem;
import com.enderio.enderio.content.filters.redstone.RedstoneANDFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneCountFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneNANDFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneNORFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneNOTFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneORFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneSensorFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneTLatchFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneTimerFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneXNORFilter;
import com.enderio.enderio.content.filters.redstone.RedstoneXORFilter;
import com.enderio.enderio.content.filters.soul.EnderSoulFilterItem;
import com.enderio.enderio.content.storage.fluid_tank.FluidTankBlockItem;
import com.enderio.enderio.content.tools.LevitationStaffItem;
import com.enderio.enderio.content.tools.PoweredToggledItem;
import com.enderio.enderio.content.travel.TravelStaffItem;
import com.enderio.enderio.foundation.soul.SoulCapabilityProviders;
import com.enderio.core.platform.Services;
import java.util.List;

/**
 * Item capability registrations. Called during mod construction from {@code EnderIO.init}; the platform services queue
 * them for the loader's registration event. Conduit bundle capabilities and proxyable capabilities are NeoForge only
 * ({@code platform.neoforge.NeoForgeCapabilities}).
 */
public class EIOCapabilityProviders {

    public static void register() {
        // Register item energy handlers
        Services.TRANSFER.exposeItemEnergy(() -> EIODataComponents.ENERGY, PoweredToggledItem.ENERGY_CAPACITY,
            List.of(EIOItems.LEVITATION_STAFF, EIOItems.ELECTROMAGNET));
        Services.TRANSFER.exposeItemEnergy(() -> EIODataComponents.ENERGY, TravelStaffItem.ENERGY_CAPACITY,
            List.of(EIOItems.TRAVEL_STAFF));
        // Capacitor Banks (the handler splits transfers evenly across stacked items)
        for (var capacitorBankItem : EIOBlocks.CAPACITOR_BANK_ITEMS.values()) {
            Services.TRANSFER.exposeItemEnergy(() -> EIODataComponents.ENERGY, CapacitorBankItem.ENERGY_CAPACITY,
                List.of(capacitorBankItem));
        }

        // Register item fluid handlers
        Services.TRANSFER.exposeItemFluids(() -> EIODataComponents.ITEM_FLUID_CONTENT,
            stack -> LevitationStaffItem.FLUID_CAPACITY, LevitationStaffItem.VALID_FLUID, List.of(EIOItems.LEVITATION_STAFF));
        Services.TRANSFER.exposeItemFluids(() -> EIODataComponents.ITEM_FLUID_CONTENT,
            stack -> ColdFireIgniter.FLUID_CAPACITY, ColdFireIgniter.VALID_FLUID, List.of(EIOItems.COLD_FIRE_IGNITER));
        Services.TRANSFER.exposeItemFluids(() -> EIODataComponents.ITEM_FLUID_CONTENT,
            stack -> VoidVialItem.FLUID_CAPACITY, VoidVialItem.VALID_FLUID, List.of(EIOItems.VOID_VIAL));
        Services.TRANSFER.exposeItemFluids(() -> EIODataComponents.ITEM_FLUID_CONTENT, FluidTankBlockItem.FLUID_CAPACITY,
            List.of(EIOBlocks.FLUID_TANK_ITEM, EIOBlocks.PRESSURIZED_FLUID_TANK_ITEM));

        // region Filters

        // Filter menu providers
        EnderIOCapabilities.FILTER_MENU_PROVIDER.registerItems(AbstractFilterItem.FILTER_MENU_PROVIDER, List.of(EIOItems.BASIC_ITEM_FILTER, EIOItems.ADVANCED_ITEM_FILTER, EIOItems.BIG_ITEM_FILTER, EIOItems.BIG_ADVANCED_ITEM_FILTER, EIOItems.BASIC_SOUL_FILTER, EIOItems.LIMITED_ITEM_FILTER));

        // Filter providers
        EnderIOCapabilities.ITEM_FILTER.registerItems(EnderItemFilterItem.ITEM_FILTER_PROVIDER, List.of(EIOItems.BASIC_ITEM_FILTER, EIOItems.ADVANCED_ITEM_FILTER, EIOItems.BIG_ITEM_FILTER, EIOItems.BIG_ADVANCED_ITEM_FILTER));

        EnderIOCapabilities.ITEM_FILTER.registerItems(LimitedItemFilterItem.ITEM_FILTER_PROVIDER, List.of(EIOItems.LIMITED_ITEM_FILTER));

        EnderIOCapabilities.FLUID_FILTER.registerItems(EnderFluidFilterItem.FLUID_FILTER_PROVIDER, List.of(EIOItems.BASIC_FLUID_FILTER));

        EnderIOCapabilities.SOUL_FILTER.registerItems(EnderSoulFilterItem.ENTITY_FILTER_PROVIDER, List.of(EIOItems.BASIC_SOUL_FILTER));

        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> RedstoneNOTFilter.INSTANCE, List.of(EIOItems.NOT_FILTER));
        EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.registerItems((s, c) -> RedstoneNOTFilter.INSTANCE, List.of(EIOItems.NOT_FILTER));

        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneORFilter(s), List.of(EIOItems.OR_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneANDFilter(s), List.of(EIOItems.AND_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneNORFilter(s), List.of(EIOItems.NOR_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneNANDFilter(s), List.of(EIOItems.NAND_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneXORFilter(s), List.of(EIOItems.XOR_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneXNORFilter(s), List.of(EIOItems.XNOR_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneTLatchFilter(s), List.of(EIOItems.TLATCH_FILTER));
        EnderIOCapabilities.REDSTONE_INSERT_FILTER.registerItems((s, c) -> new RedstoneCountFilter(s), List.of(EIOItems.COUNT_FILTER));

        EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.registerItems((s, c) -> RedstoneSensorFilter.INSTANCE, List.of(EIOItems.SENSOR_FILTER));
        EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.registerItems((s, c) -> new RedstoneTimerFilter(s), List.of(EIOItems.TIMER_FILTER));

        // endregion

        // TODO: Testing the waters on doing capabilities by hand.
        // Register soul bindable items
        EnderIOCapabilities.SOUL_BINDABLE_ITEM.registerItems(SoulCapabilityProviders.COMPONENT_SOUL_BINDABLE_PROVIDER, List.of(EIOItems.BROKEN_SPAWNER, EIOBlocks.POWERED_SPAWNER_ITEM, EIOBlocks.SOUL_ENGINE_ITEM));

        // Solar Panels (soul bindable)
        for (var solarPanelItem : EIOBlocks.SOLAR_PANEL_ITEMS.values()) {
            EnderIOCapabilities.SOUL_BINDABLE_ITEM.registerItems(SoulCapabilityProviders.COMPONENT_SOUL_BINDABLE_PROVIDER, List.of(solarPanelItem));
        }

        // Register read-only soul bindable items
        // Soul vial uses a read-only ISoulBindable because the soul vial is a storage which can be used for binding, but is not directly bound to.
        EnderIOCapabilities.SOUL_BINDABLE_ITEM.registerItems(SoulCapabilityProviders.READ_ONLY_COMPONENT_SOUL_BINDABLE_PROVIDER, List.of(EIOItems.SOUL_VIAL));

        // Register single soul handler items
        EnderIOCapabilities.SOUL_HANDLER_ITEM.registerItems(SoulCapabilityProviders.SINGLE_COMPONENT_SOUL_HANDLER_PROVIDER, List.of(EIOItems.SOUL_VIAL));

        // Conduit facades
        EnderIOCapabilities.CONDUIT_FACADE_PROVIDER.registerItems(ComponentBackedConduitFacadeProvider.PROVIDER, List.of(EIOItems.CONDUIT_FACADE, EIOItems.TRANSPARENT_CONDUIT_FACADE, EIOItems.HARDENED_CONDUIT_FACADE, EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE));
    }
}
