package com.enderio.core.platform.client;

import com.enderio.core.platform.PlatformEvents;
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

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Client registration hooks. Only use from client-only code (e.g. a client entry point), through
 * {@link ClientServices#CLIENT}.
 * <p>
 * Register during mod construction (NeoForge) / the client initializer (Fabric). Types are passed as suppliers
 * because the registries are not filled yet when registrations are made.
 */
public interface PlatformClient {

    /**
     * Runs on the client main thread after common setup (NeoForge {@code FMLClientSetupEvent} work queue;
     * Fabric: at the end of the client initializer).
     */
    void onClientSetup(Runnable task);

    void onClientTick(PlatformEvents.TickPhase phase, Consumer<Minecraft> callback);

    <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
        Supplier<? extends BlockEntityType<? extends T>> type, BlockEntityRendererProvider<T, S> provider);

    <T extends Entity> void registerEntityRenderer(Supplier<? extends EntityType<? extends T>> type,
        EntityRendererProvider<T> provider);

    void registerKeyMapping(KeyMapping keyMapping);

    <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
        Supplier<? extends MenuType<? extends M>> type, MenuScreens.ScreenConstructor<M, U> constructor);

    /**
     * Registers a custom block state model type, used in blockstate files as {@code "type": "<id>"}.
     * <p>
     * The models are plain vanilla {@link BlockStateModel.Unbaked}s; the loader adapts them to its own custom-model
     * interface (NeoForge {@code CustomUnbakedBlockStateModel}, Fabric {@code CustomUnbakedBlockStateModel} from the
     * model loading API), so shared models no longer implement a loader interface.
     */
    void registerBlockStateModelType(Identifier id, MapCodec<? extends BlockStateModel.Unbaked> codec);

    /**
     * Registers an item model type, used in {@code items/*.json} as {@code "type": "<id>"}.
     */
    void registerItemModelType(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec);

    /**
     * Registers a special model renderer type ({@code "type": "minecraft:special"} with {@code "model": {"type": ...}}).
     */
    void registerSpecialModelRenderer(Identifier id, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec);

    /**
     * Registers the model (textures and tint) of a source fluid and its flowing variant.
     */
    void registerFluidModel(FluidModel.Unbaked model, Supplier<? extends Fluid> source, Supplier<? extends Fluid> flowing);

    /**
     * Adds an overlay drawn on stacks of {@code item} in GUIs.
     */
    void registerItemDecorator(Supplier<? extends ItemLike> item, ItemDecorator decorator);
}
