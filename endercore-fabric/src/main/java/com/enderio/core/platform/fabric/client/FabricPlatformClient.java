package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.client.LevelAwareBlockStateModel;
import com.enderio.core.platform.client.RenderStateData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Optional;
import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.client.HudLayer;
import com.enderio.core.platform.client.StandaloneModel;
import com.mojang.math.Transformation;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import com.enderio.core.platform.fabric.mixin.client.SkullBlockRendererAccessor;
import java.util.OptionalInt;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;
import java.util.Collection;
import java.util.function.BiConsumer;
import java.util.function.Function;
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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Client registrations on Fabric API: renderer registries, {@link KeyMappingHelper}, vanilla {@link MenuScreens},
 * the model loading API ({@link CustomUnbakedBlockStateModel}, via {@link BlockStateModelAdapter}; level-aware models
 * through {@link FabricLevelAwareBlockStateModel}; standalone models as extra models), vanilla item model and special
 * renderer id mappers, {@link FluidRenderingRegistry}, {@link ExtractItemDecorationsCallback}, block entity render
 * data for model data ({@link FabricModelData}), plain vanilla quads ({@link FabricQuads}), the rendering registries
 * and events (tooltip components, tints, render layers, particles, model layers, PiP, HUD, level render events), and
 * endercore client mixins where Fabric API has no hook ({@link FabricClientHooks}, {@link ScreenLayers}).
 * Registrations that need a registered object wait for it ({@link FabricRegistration}).
 * <p>
 * Client setup tasks run from {@code EnderCoreFabricClient}, after every mod's client entry point.
 */
public final class FabricPlatformClient implements PlatformClient {
    static final PendingRegistrations<Runnable> CLIENT_SETUP = new PendingRegistrations<>("client setup tasks");
    /** NeoForge's default water tint (its water tint source without a level). */
    private static final int DEFAULT_WATER_COLOR = 0xFF3F76E4;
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
        // Shared blockstate files use NeoForge's "type" key for it.
        BlockStateTypeKeys.register(id);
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

    @Override
    public void registerKeyMappingCategory(KeyMapping.Category category) {
        // Vanilla's category list (NeoForge: RegisterKeyMappingsEvent#registerCategory). Categories are records, so
        // registering the id makes the given instance known too.
        try {
            KeyMapping.Category.register(category.id());
        } catch (IllegalArgumentException alreadyRegistered) {
            // Registered before; nothing to do.
        }
    }

    // region Models and model data

    @Override
    public EnderModelData getModelData(BlockAndTintGetter level, BlockPos pos) {
        return FabricModelData.get(level, pos);
    }

    @Override
    public StandaloneModel<BlockStateModelPart> standaloneBlockModelPart(Identifier modelId) {
        return FabricStandaloneModels.blockModelPart(modelId);
    }

    @Override
    public StandaloneModel<QuadCollection> standaloneQuadCollection(Identifier modelId) {
        return FabricStandaloneModels.quadCollection(modelId);
    }

    @Override
    public void onRegisterStandaloneModels(Consumer<StandaloneModel.Registrar> callback) {
        FabricStandaloneModels.onRegister(callback);
    }

    // endregion

    // region Quads

    @Override
    public BakedQuad copyQuad(BakedQuad quad, long packedUV0, long packedUV1, long packedUV2, long packedUV3,
        Direction direction, BakedQuad.MaterialInfo materialInfo) {
        return FabricQuads.copy(quad, packedUV0, packedUV1, packedUV2, packedUV3, direction, materialInfo);
    }

    @Override
    public BakedQuad transformQuad(BakedQuad quad, Transformation transformation) {
        return FabricQuads.transform(quad, transformation);
    }

    @Override
    public BakedQuad colorQuad(BakedQuad quad, int argb) {
        return FabricQuads.color(quad, argb);
    }

    @Override
    public BakedQuad createQuad(Vector3fc position0, Vector3fc position1, Vector3fc position2, Vector3fc position3,
        long packedUV0, long packedUV1, long packedUV2, long packedUV3, Direction direction,
        BakedQuad.MaterialInfo materialInfo, Vector3fc normal) {
        // Vanilla quads have no stored normal (it is derived from the positions).
        return FabricQuads.create(position0, position1, position2, position3, packedUV0, packedUV1, packedUV2,
            packedUV3, direction, materialInfo);
    }

    // endregion

    // region Rendering registrations

    @Override
    public <T extends TooltipComponent> void registerTooltipComponent(Class<T> type,
        Function<? super T, ? extends ClientTooltipComponent> factory) {
        ClientTooltipComponentCallback.EVENT.register(data -> type.isInstance(data) ? factory.apply(type.cast(data)) : null);
    }

    @Override
    public void registerBlockTintSources(List<BlockTintSource> tintSources,
        Collection<? extends Supplier<? extends Block>> blocks) {
        List<Supplier<? extends Block>> blockList = List.copyOf(blocks);
        FabricRegistration.whenRegistered(blockList, () -> BlockColorRegistry.register(tintSources,
            blockList.stream().map(Supplier::get).toArray(Block[]::new)));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void registerPlayerRenderLayer(
        Function<? super AvatarRenderer<AbstractClientPlayer>, ? extends RenderLayer<AvatarRenderState, PlayerModel>> factory) {
        // Players only (every skin model type has its own renderer); mannequins are a different entity type.
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (entityType == EntityTypes.PLAYER && renderer instanceof AvatarRenderer<?> avatarRenderer) {
                helper.register(factory.apply((AvatarRenderer<AbstractClientPlayer>) avatarRenderer));
            }
        });
    }

    @Override
    public void registerAvatarRenderStateModifier(BiConsumer<? super Avatar, ? super AvatarRenderState> modifier) {
        FabricClientHooks.AVATAR_RENDER_STATE.add(modifier);
    }

    @Override
    public <T extends ParticleOptions> void registerParticleProvider(Supplier<? extends ParticleType<T>> type,
        Function<SpriteSet, ? extends ParticleProvider<T>> factory) {
        FabricRegistration.whenRegistered(type, () -> ParticleProviderRegistry.getInstance()
            .register(type.get(), (ParticleProviderRegistry.PendingParticleProvider<T>) factory::apply));
    }

    @Override
    public void registerParticleGroup(ParticleRenderType renderType, Function<ParticleEngine, ParticleGroup<?>> factory) {
        ParticleGroupRegistry.register(renderType, factory);
    }

    @Override
    public <T extends PictureInPictureRenderState> void registerPictureInPictureRenderer(Class<T> stateClass,
        Supplier<PictureInPictureRenderer<T>> factory) {
        // Fabric keys the renderer by its getRenderStateClass(), which is the class NeoForge's map is keyed by.
        PictureInPictureRendererRegistry.register(context -> factory.get());
    }

    @Override
    public void registerModelLayer(ModelLayerLocation location, Supplier<LayerDefinition> definition) {
        ModelLayerRegistry.registerModelLayer(location, definition::get);
    }

    @Override
    public void registerSkullModel(SkullBlock.Type type, ModelLayerLocation location,
        Function<ModelPart, SkullModelBase> factory, @Nullable Identifier texture) {
        FabricClientHooks.SKULL_MODELS.put(type, new FabricClientHooks.SkullModelFactory(location, factory));
        if (texture != null) {
            SkullBlockRendererAccessor.endercore$skinByType().put(type, texture);
        }
    }

    @Override
    public void registerHudLayer(HudLayer.Vanilla above, Identifier id, HudLayer layer) {
        Identifier vanillaId = switch (above) {
        case CROSSHAIR -> VanillaHudElements.CROSSHAIR;
        };
        // "Above" = drawn after (NeoForge registerAbove).
        HudElementRegistry.attachElementAfter(vanillaId, id, layer::render);
    }

    @Override
    public <T> void registerLevelRenderer(Identifier id, LevelRenderExtractor<T> extractor,
        LevelRenderSubmitter<T> submitter) {
        FabricLevelRendering.registerLevelRenderer(id, extractor, submitter);
    }

    @Override
    public void registerBlockOutlineRenderer(BlockOutlineExtractor extractor) {
        FabricLevelRendering.registerBlockOutlineRenderer(extractor);
    }

    // endregion

    // region Input and tooltips

    @Override
    public void onMouseScroll(MouseScrollHandler handler) {
        FabricClientHooks.MOUSE_SCROLL.add(handler);
    }

    @Override
    public void onMovementInputUpdate(BiConsumer<Player, ClientInput> callback) {
        FabricClientHooks.MOVEMENT_INPUT.add(callback);
    }

    @Override
    public void onItemTooltip(ItemTooltipCallback callback) {
        // NeoForge's ItemTooltipEvent carries the client player (null in menus without a world).
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) ->
            callback.onTooltip(stack, context, Minecraft.getInstance().player, lines));
    }

    // endregion

    // region Screens and fluid appearance

    @Override
    public void pushScreenLayer(Screen screen) {
        ScreenLayers.of(Minecraft.getInstance().gui).endercore$pushScreenLayer(screen);
    }

    @Override
    public void popScreenLayer() {
        ScreenLayers.of(Minecraft.getInstance().gui).endercore$popScreenLayer();
    }

    @Override
    public OptionalInt fluidTint(Fluid fluid) {
        if (fluid.isSame(Fluids.WATER)) {
            // Vanilla's water tint source is white without a level (it reads the biome); NeoForge's water tint source
            // returns the default water colour there, which is what tanks and gauges show.
            return OptionalInt.of(DEFAULT_WATER_COLOR);
        }

        FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
        BlockTintSource tintSource = model.tintSource();
        return tintSource != null
            ? OptionalInt.of(tintSource.color(fluid.defaultFluidState().createLegacyBlock()))
            : OptionalInt.empty();
    }

    @Override
    public OptionalInt fluidTint(FluidStack stack) {
        // Vanilla tint sources do not see stack components; the fluid decides.
        return fluidTint(stack.getFluid());
    }

    // endregion

    // region Loader extensions of vanilla rendering

    @Override
    public void collectParts(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
        RandomSource random, List<BlockStateModelPart> parts) {
        if (model instanceof LevelAwareBlockStateModel levelAware) {
            levelAware.collectParts(level, pos, state, random, parts);
        } else {
            // Vanilla parts; a Fabric model that emits level-dependent quads shows its default quads here.
            model.collectParts(random, parts);
        }
    }

    @Override
    public boolean hasMaterialFlag(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
        int flag) {
        return (model.materialFlags(level, pos, state, RandomSource.create(state.getSeed(pos))) & flag) != 0;
    }

    @Override
    public BakedQuad.MaterialInfo materialInfo(BakedQuad.@Nullable MaterialInfo template, TextureAtlasSprite sprite,
        ChunkSectionLayer layer, RenderType itemRenderType, RenderType itemGlintRenderType,
        RenderType itemGlintSpecialRenderType, int tintIndex, @Nullable Direction shadeDirectionOverride,
        int lightEmission) {
        // Vanilla has no ambient occlusion component (it is per part).
        return new BakedQuad.MaterialInfo(sprite, layer, itemRenderType, itemGlintRenderType, itemGlintSpecialRenderType,
            tintIndex, shadeDirectionOverride, lightEmission);
    }

    @Override
    public void submitMultiLayerBlockModel(SubmitNodeCollector collector, PoseStack poseStack,
        List<BlockStateModelPart> parts, boolean translucent, int[] tints, int lightCoords, int overlayCoords,
        int outlineColor) {
        FabricBlockModelSubmit.submit(collector, poseStack, parts, translucent, tints, lightCoords, overlayCoords,
            outlineColor);
    }

    @Override
    public void submitPictureInPicture(GuiGraphicsExtractor graphics, PictureInPictureRenderState state) {
        // Fabric API's transitive access widener opens these fields (vanilla submits its own PiP states this way).
        graphics.guiRenderState.addPicturesInPictureState(state);
    }

    @Override
    @Nullable
    public ScreenRectangle currentScissor(GuiGraphicsExtractor graphics) {
        return graphics.scissorStack.peek();
    }

    @Override
    public void setItemTooltipForNextFrame(GuiGraphicsExtractor graphics, Font font, List<Component> lines,
        Optional<TooltipComponent> image, ItemStack stack, int mouseX, int mouseY) {
        graphics.setTooltipForNextFrame(font, lines, image, mouseX, mouseY);
    }

    @Override
    public <T> RenderStateData<T> renderStateData(Identifier id) {
        RenderStateDataKey<T> key = RenderStateDataKey.create(id::toString);
        return new RenderStateData<>() {
            @Override
            @Nullable
            public T get(EntityRenderState state) {
                return state.getData(key);
            }

            @Override
            public void set(EntityRenderState state, @Nullable T value) {
                state.setData(key, value);
            }
        };
    }

    @Override
    public boolean shouldRenderFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighbor,
        Direction direction) {
        return Block.shouldRenderFace(state, neighbor, direction);
    }

    // endregion
}
