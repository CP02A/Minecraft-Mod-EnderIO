package com.enderio.core.platform.fabric;

import com.enderio.core.platform.PlatformMenus;
import com.enderio.core.platform.fabric.mixin.MenuTypeAccessor;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Menus with opening data use Fabric's {@link ExtendedMenuType}. The opening data is the raw bytes the shared
 * {@code extraData} writer produced, so the shared menu factories read the same buffer layout as on NeoForge.
 * <p>
 * {@link ExtendedMenuType} has no feature flag parameter, so the {@code requiredFeatures} overload sets them afterwards
 * through {@link MenuTypeAccessor}.
 */
public final class FabricPlatformMenus implements PlatformMenus {
    @Override
    public <M extends AbstractContainerMenu> MenuType<M> createMenuType(MenuFactory<M> factory) {
        return new ExtendedMenuType<>((containerId, inventory, data) -> factory.create(containerId, inventory,
            buffer(data, inventory)), ByteBufCodecs.BYTE_ARRAY);
    }

    @Override
    public <M extends AbstractContainerMenu> MenuType<M> createMenuType(MenuFactory<M> factory,
        FeatureFlagSet requiredFeatures) {
        MenuType<M> type = createMenuType(factory);
        ((MenuTypeAccessor) type).endercore$setRequiredFeatures(requiredFeatures);
        return type;
    }

    @Override
    public void openMenu(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        byte[] data;
        try {
            extraData.accept(buf);
            data = new byte[buf.readableBytes()];
            buf.readBytes(data);
        } finally {
            buf.release();
        }

        player.openMenu(new ExtendedMenuProvider<byte[]>() {
            @Override
            public byte[] getScreenOpeningData(ServerPlayer player) {
                return data;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
                return provider.createMenu(containerId, inventory, player);
            }

            @Override
            public boolean shouldCloseCurrentScreen() {
                return provider.shouldCloseCurrentScreen();
            }
        });
    }

    private static RegistryFriendlyByteBuf buffer(byte[] data, Inventory inventory) {
        return new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), inventory.player.registryAccess());
    }
}
