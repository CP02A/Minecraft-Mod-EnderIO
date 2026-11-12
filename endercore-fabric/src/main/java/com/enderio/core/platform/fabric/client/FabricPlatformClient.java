package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.client.ItemDecorator;
import com.enderio.core.platform.client.PlatformClient;
import com.enderio.core.platform.fabric.FabricRegistration;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ExtractItemDecorationsCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Client registrations on Fabric API: renderer registries, {@link KeyMappingHelper}, vanilla {@link MenuScreens},
 * the model loading API ({@link CustomUnbakedBlockStateModel}, via {@link BlockStateModelAdapter}), vanilla item model
 * and special renderer id mappers, {@link FluidRenderingRegistry} and {@link ExtractItemDecorationsCallback}.
 * Registrations that need a registered object wait for it ({@link FabricRegistration}).
 * <p>
 * Client setup tasks run from {@code EnderCoreFabricClient}, after every mod's client entry point.
 */
public final class FabricPlatformClient implements PlatformClient {
    static final PendingRegistrations<Runnable> CLIENT_SETUP = new PendingRegistrations<>("client setup tasks");
    private static final Map<Item, List<ItemDecorator>> DECORATORS = new ConcurrentHashMap<>();
    private static boolean decoratorsHooked;

    static void runClientSetup() {
        if (!CLIENT_SETUP.isClosed()) {
            CLIENT_SETUP.replay(Runnable::run);
        }
    }

    @Override
    public void onClientSetup(Runnable task) {
        CLIENT_SETUP.add(task);
    }

    @Override
    public void onClientTick(PlatformEvents.TickPhase phase, Consumer<Minecraft> callback) {
        switch (phase) {
        case START -> ClientTickEvents.START_CLIENT_TICK.register(callback::accept);
        case END -> ClientTickEvents.END_CLIENT_TICK.register(callback::accept);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
        Supplier<? extends BlockEntityType<? extends T>> type, BlockEntityRendererProvider<T, S> provider) {
        FabricRegistration.whenRegistered(type, () -> BlockEntityRendererRegistry.register(
            (BlockEntityType<T>) type.get(), provider));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Entity> void registerEntityRenderer(Supplier<? extends EntityType<? extends T>> type,
        EntityRendererProvider<T> provider) {
        FabricRegistration.whenRegistered(type, () -> EntityRendererRegistry.register(
            (EntityType<? extends T>) type.get(), provider));
    }

    @Override
    public void registerKeyMapping(KeyMapping keyMapping) {
        KeyMappingHelper.registerKeyMapping(keyMapping);
    }

    @Override
    public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
        Supplier<? extends MenuType<? extends M>> type, MenuScreens.ScreenConstructor<M, U> constructor) {
        FabricRegistration.whenRegistered(type, () -> MenuScreens.register(type.get(), constructor));
    }

    @Override
    public void registerBlockStateModelType(Identifier id, MapCodec<? extends BlockStateModel.Unbaked> codec) {
        CustomUnbakedBlockStateModel.register(id, BlockStateModelAdapter.adapt(codec));
    }

    @Override
    public void registerItemModelType(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec) {
        ItemModels.ID_MAPPER.put(id, codec);
    }

    @Override
    public void registerSpecialModelRenderer(Identifier id, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec) {
        SpecialModelRenderers.ID_MAPPER.put(id, codec);
    }

    @Override
    public void registerFluidModel(FluidModel.Unbaked model, Supplier<? extends Fluid> source,
        Supplier<? extends Fluid> flowing) {
        FabricRegistration.whenRegistered(List.of(source, flowing),
            () -> FluidRenderingRegistry.register(source.get(), flowing.get(), model));
    }

    @Override
    public synchronized void registerItemDecorator(Supplier<? extends ItemLike> item, ItemDecorator decorator) {
        if (!decoratorsHooked) {
            decoratorsHooked = true;
            ExtractItemDecorationsCallback.EVENT.register((graphics, font, stack, x, y) -> {
                List<ItemDecorator> decorators = DECORATORS.get(stack.getItem());
                if (decorators != null) {
                    for (ItemDecorator itemDecorator : decorators) {
                        itemDecorator.render(graphics, font, stack, x, y);
                    }
                }
            });
        }

        FabricRegistration.whenRegistered(item, () -> DECORATORS
            .computeIfAbsent(item.get().asItem(), key -> new CopyOnWriteArrayList<>())
            .add(decorator));
    }
}
