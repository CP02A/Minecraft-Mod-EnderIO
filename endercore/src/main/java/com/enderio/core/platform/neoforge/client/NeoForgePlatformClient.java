package com.enderio.core.platform.neoforge.client;

import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.client.ItemDecorator;
import com.enderio.core.platform.client.PlatformClient;
import com.mojang.serialization.MapCodec;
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
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Queues client registrations; {@link NeoForgeClientModBusHooks} replays them in the matching mod-bus events.
 */
public final class NeoForgePlatformClient implements PlatformClient {
    static final PendingRegistrations<Runnable> CLIENT_SETUP = new PendingRegistrations<>("client setup tasks");
    static final PendingRegistrations<Consumer<EntityRenderersEvent.RegisterRenderers>> RENDERERS =
        new PendingRegistrations<>("renderers");
    static final PendingRegistrations<KeyMapping> KEY_MAPPINGS = new PendingRegistrations<>("key mappings");
    static final PendingRegistrations<Consumer<RegisterMenuScreensEvent>> MENU_SCREENS =
        new PendingRegistrations<>("menu screens");
    static final PendingRegistrations<Consumer<RegisterBlockStateModels>> BLOCK_STATE_MODELS =
        new PendingRegistrations<>("block state model types");
    static final PendingRegistrations<Consumer<RegisterItemModelsEvent>> ITEM_MODELS =
        new PendingRegistrations<>("item model types");
    static final PendingRegistrations<Consumer<RegisterSpecialModelRendererEvent>> SPECIAL_MODELS =
        new PendingRegistrations<>("special model renderers");
    static final PendingRegistrations<Consumer<RegisterFluidModelsEvent>> FLUID_MODELS =
        new PendingRegistrations<>("fluid models");
    static final PendingRegistrations<Consumer<RegisterItemDecorationsEvent>> ITEM_DECORATORS =
        new PendingRegistrations<>("item decorators");

    @Override
    public void onClientSetup(Runnable task) {
        CLIENT_SETUP.add(task);
    }

    @Override
    public void onClientTick(PlatformEvents.TickPhase phase, Consumer<Minecraft> callback) {
        switch (phase) {
        case START -> NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> callback.accept(Minecraft.getInstance()));
        case END -> NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> callback.accept(Minecraft.getInstance()));
        }
    }

    @Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
        Supplier<? extends BlockEntityType<? extends T>> type, BlockEntityRendererProvider<T, S> provider) {
        RENDERERS.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(Supplier<? extends EntityType<? extends T>> type,
        EntityRendererProvider<T> provider) {
        RENDERERS.add(event -> event.registerEntityRenderer(type.get(), provider));
    }

    @Override
    public void registerKeyMapping(KeyMapping keyMapping) {
        KEY_MAPPINGS.add(keyMapping);
    }

    @Override
    public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
        Supplier<? extends MenuType<? extends M>> type, MenuScreens.ScreenConstructor<M, U> constructor) {
        MENU_SCREENS.add(event -> event.register(type.get(), constructor));
    }

    @Override
    public void registerBlockStateModelType(Identifier id, MapCodec<? extends BlockStateModel.Unbaked> codec) {
        var adapted = BlockStateModelAdapter.adapt(codec);
        BLOCK_STATE_MODELS.add(event -> event.registerModel(id, adapted));
    }

    @Override
    public void registerItemModelType(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec) {
        ITEM_MODELS.add(event -> event.register(id, codec));
    }

    @Override
    public void registerSpecialModelRenderer(Identifier id, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec) {
        SPECIAL_MODELS.add(event -> event.register(id, codec));
    }

    @Override
    public void registerFluidModel(FluidModel.Unbaked model, Supplier<? extends Fluid> source,
        Supplier<? extends Fluid> flowing) {
        FLUID_MODELS.add(event -> event.register(model, source, flowing));
    }

    @Override
    public void registerItemDecorator(Supplier<? extends ItemLike> item, ItemDecorator decorator) {
        IItemDecorator adapted = decorator instanceof IItemDecorator neoForgeDecorator ? neoForgeDecorator : decorator::render;
        ITEM_DECORATORS.add(event -> event.register(item.get(), adapted));
    }
}
