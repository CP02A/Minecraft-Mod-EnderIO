package com.enderio.enderio.content.filters.redstone;

import com.enderio.core.platform.BlockLookup;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.minecraft.world.InteractionResult;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.filter.RedstoneFilter;
import com.enderio.enderio.api.filter.RedstoneInputFilter;
import com.enderio.enderio.api.filter.RedstoneOutputFilter;
import com.enderio.enderio.content.filters.FiltersLang;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOMenus;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class RedstoneFilterItem extends Item {

    // Insert filters
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> AND_FILTER_PROVIDER =
        (stack, v) -> new RedstoneANDFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> COUNT_FILTER_PROVIDER =
        (stack, v) -> new RedstoneCountFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> NAND_FILTER_PROVIDER =
        (stack, v) -> new RedstoneNANDFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> NOR_FILTER_PROVIDER =
        (stack, v) -> new RedstoneNORFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> OR_FILTER_PROVIDER =
        (stack, v) -> new RedstoneORFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> TLATCH_FILTER_PROVIDER =
        (stack, v) -> new RedstoneTLatchFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> XNOR_FILTER_PROVIDER =
        (stack, v) -> new RedstoneXNORFilter(stack);
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> XOR_FILTER_PROVIDER =
        (stack, v) -> new RedstoneXORFilter(stack);

    // Extract filters
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneInputFilter> SENSOR_FILTER_PROVIDER =
        (stack, v) -> RedstoneSensorFilter.INSTANCE;
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneInputFilter> TIMER_FILTER_PROVIDER =
        (stack, v) -> new RedstoneTimerFilter(stack);

    // Insert & Extract filters
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneOutputFilter> NOT_FILTER_PROVIDER_INSERT =
        (stack, v) -> RedstoneNOTFilter.INSTANCE;
    public static final BlockLookup.Provider<ItemStack, @Nullable Void, RedstoneInputFilter> NOT_FILTER_PROVIDER_EXTRACT =
        (stack, v) -> RedstoneNOTFilter.INSTANCE;

    private final Type type;

    public RedstoneFilterItem(Properties properties, Type type) {
        super(type.componentApplicator().apply(properties));
        this.type = type;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand usedHand) {
        var menu = type.menu();
        if (player instanceof ServerPlayer serverPlayer && menu != null && player.isSteppingCarefully()) {
            openMenu(serverPlayer);
        }
        return super.use(level, player, usedHand);
    }

    private void openMenu(ServerPlayer player) {
        // The menus read the filter from the main hand item.
        Component title = player.getMainHandItem().getHoverName();
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return title;
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
                return type.menu().create(containerId, inventory);
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
        
        // Create a filter instance to check if it's configured
        RedstoneFilter filter = EnderIOCapabilities.REDSTONE_INSERT_FILTER.find(stack, null);
        if (filter == null) {
            filter = EnderIOCapabilities.REDSTONE_EXTRACT_FILTER.find(stack, null);
        }

        if (filter != null) {
            if (filter.isConfigured()) {
                tooltipComponents.accept(FiltersLang.CONFIGURED);
            } else if (type.menu() != null) {
                tooltipComponents.accept(FiltersLang.UNCONFIGURED_HINT);
            }
        }
    }

    public enum Type {
        NOT(p -> p, null),
        OR(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        AND(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        NOR(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        NAND(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        XOR(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        XNOR(p -> p.component(EIODataComponents.REDSTONE_FILTER_DOUBLE_CHANNEL, DoubleRedstoneChannel.INSTANCE), EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER::get),
        TLATCH(p -> p.component(EIODataComponents.REDSTONE_TLATCH_FILTER, RedstoneTLatchFilter.INSTANCE), null),
        COUNT(p -> p.component(EIODataComponents.REDSTONE_COUNT_FILTER, RedstoneCountFilter.INSTANCE), EIOMenus.REDSTONE_COUNT_FILTER::get),
        SENSOR(p -> p, null),
        TIMER(p -> p.component(EIODataComponents.REDSTONE_TIMER_FILTER, RedstoneTimerFilter.INSTANCE), EIOMenus.REDSTONE_TIMER_FILTER::get);

        private UnaryOperator<Item.Properties> componentApplicator;

        @Nullable
        private Supplier<MenuType<?>> menu;

        Type(UnaryOperator<Item.Properties> componentApplicator, @Nullable Supplier<MenuType<?>> menu) {
            this.componentApplicator = componentApplicator;
            this.menu = menu;
        }

        public UnaryOperator<Item.Properties> componentApplicator() {
            return componentApplicator;
        }

        public @Nullable MenuType<?> menu() {
            if (menu == null) {
                return null;
            }

            return menu.get();
        }
    }
}
