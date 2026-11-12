package com.enderio.enderio.api;

import com.enderio.core.platform.BlockLookup;
import com.enderio.core.platform.ItemLookup;
import com.enderio.core.platform.Services;
import com.enderio.enderio.api.capacitor.ICapacitorExtension;
import com.enderio.enderio.api.conduits.facade.ConduitFacadeProvider;
import com.enderio.enderio.api.filter.FilterMenuProvider;
import com.enderio.enderio.api.filter.FluidFilter;
import com.enderio.enderio.api.filter.ItemFilter;
import com.enderio.enderio.api.filter.RedstoneInputFilter;
import com.enderio.enderio.api.filter.RedstoneOutputFilter;
import com.enderio.enderio.api.filter.SoulFilter;
import com.enderio.enderio.api.io.SideConfig;
import com.enderio.enderio.api.soul.binding.SoulBindable;
import com.enderio.enderio.api.soul.storage.SoulHandler;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * Ender IO's own API lookups ("capabilities"). On NeoForge each one is the {@code BlockCapability} or
 * {@code ItemCapability} with the same id and type, so other mods can still query them through NeoForge.
 */
public class EnderIOCapabilities {
    public static final BlockLookup<SideConfig, @Nullable Direction> SIDE_CONFIG = Services.LOOKUPS
        .sidedBlock(EnderIOAPI.rl("side_config"), SideConfig.class);

    public static final ItemLookup<ICapacitorExtension, @Nullable Void> CAPACITOR_EXTENSION = Services.LOOKUPS
        .item(EnderIOAPI.rl("capacitor_extension"), ICapacitorExtension.class);

    public static final ItemLookup<FilterMenuProvider, @Nullable Void> FILTER_MENU_PROVIDER = Services.LOOKUPS
        .item(EnderIOAPI.rl("filter_menu_provider"), FilterMenuProvider.class);

    public static final ItemLookup<ItemFilter, @Nullable Void> ITEM_FILTER = Services.LOOKUPS
        .item(EnderIOAPI.rl("item_filter"), ItemFilter.class);

    public static final ItemLookup<FluidFilter, @Nullable Void> FLUID_FILTER = Services.LOOKUPS
        .item(EnderIOAPI.rl("fluid_filter"), FluidFilter.class);

    public static final ItemLookup<SoulFilter, @Nullable Void> SOUL_FILTER = Services.LOOKUPS
        .item(EnderIOAPI.rl("soul_filter"), SoulFilter.class);

    public static final ItemLookup<SoulBindable, @Nullable Void> SOUL_BINDABLE_ITEM = Services.LOOKUPS
        .item(EnderIOAPI.rl("soul_bindable"), SoulBindable.class);

    public static final BlockLookup<SoulBindable, @Nullable Void> SOUL_BINDABLE_BLOCK = Services.LOOKUPS
        .block(EnderIOAPI.rl("soul_bindable"), SoulBindable.class);

    public static final ItemLookup<SoulHandler, @Nullable Void> SOUL_HANDLER_ITEM = Services.LOOKUPS
        .item(EnderIOAPI.rl("soul_handler"), SoulHandler.class);

    public static final BlockLookup<SoulHandler, @Nullable Direction> SOUL_HANDLER_BLOCK = Services.LOOKUPS
        .sidedBlock(EnderIOAPI.rl("soul_handler"), SoulHandler.class);

    public static final ItemLookup<ConduitFacadeProvider, @Nullable Void> CONDUIT_FACADE_PROVIDER = Services.LOOKUPS
        .item(EnderIOAPI.rl("conduit_facade_provider"), ConduitFacadeProvider.class);

    public static final ItemLookup<RedstoneOutputFilter, @Nullable Void> REDSTONE_INSERT_FILTER = Services.LOOKUPS
        .item(EnderIOAPI.rl("redstone_insert_filter"), RedstoneOutputFilter.class);

    public static final ItemLookup<RedstoneInputFilter, @Nullable Void> REDSTONE_EXTRACT_FILTER = Services.LOOKUPS
        .item(EnderIOAPI.rl("redstone_extract_filter"), RedstoneInputFilter.class);
}
