package com.enderio.core.common.registries;

import com.enderio.core.platform.PlatformMenus;
import com.enderio.core.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class MenuDeferredRegister extends DeferredRegister<MenuType<?>> {

    public static MenuDeferredRegister create(String namespace) {
        return new MenuDeferredRegister(namespace);
    }

    protected MenuDeferredRegister(String namespace) {
        super(Registries.MENU, namespace);
    }

    public <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> register(String name, MenuType.MenuSupplier<M> factory) {
        return register(name, () -> new MenuType<>(factory, FeatureFlags.DEFAULT_FLAGS));
    }

    public <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> register(String name, MenuType.MenuSupplier<M> factory, FeatureFlagSet featureFlags) {
        return register(name, () -> new MenuType<>(factory, featureFlags));
    }

    /**
     * Registers a menu type whose client-side menu is built from extra data the server writes when opening it
     * ({@link PlatformMenus#openMenu}).
     */
    public <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> register(String name, PlatformMenus.MenuFactory<M> factory) {
        return register(name, factory, FeatureFlags.DEFAULT_FLAGS);
    }

    public <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> register(String name, PlatformMenus.MenuFactory<M> factory, FeatureFlagSet featureFlags) {
        return register(name, () -> Services.MENUS.createMenuType(factory, featureFlags));
    }
}
