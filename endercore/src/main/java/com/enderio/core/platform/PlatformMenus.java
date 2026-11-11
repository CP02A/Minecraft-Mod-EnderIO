package com.enderio.core.platform;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import java.util.function.Consumer;

/**
 * Menus that send extra data from the server to the client when they open.
 * <p>
 * NeoForge: {@code IMenuTypeExtension.create} + {@code player.openMenu(provider, writer)}.
 * Fabric: {@code ExtendedMenuType} with a byte-buffer stream codec + {@code ExtendedMenuProvider}.
 */
public interface PlatformMenus {

    /**
     * Creates (does not register) a menu type whose client-side menu is built from the extra data.
     */
    <M extends AbstractContainerMenu> MenuType<M> createMenuType(MenuFactory<M> factory);

    /**
     * As {@link #createMenuType(MenuFactory)}, with the feature flags the menu type requires.
     */
    <M extends AbstractContainerMenu> MenuType<M> createMenuType(MenuFactory<M> factory, FeatureFlagSet requiredFeatures);

    /**
     * Opens a menu created by {@link #createMenuType(MenuFactory)}; {@code extraData} writes what the factory reads.
     */
    void openMenu(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData);

    @FunctionalInterface
    interface MenuFactory<M extends AbstractContainerMenu> {
        M create(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData);
    }
}
