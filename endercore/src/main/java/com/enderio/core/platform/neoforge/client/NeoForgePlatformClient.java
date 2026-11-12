package com.enderio.core.platform.neoforge.client;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.client.HudLayer;
import com.enderio.core.platform.client.ItemDecorator;
import com.enderio.core.platform.client.PlatformClient;
import com.enderio.core.platform.client.StandaloneModel;
import com.enderio.core.platform.neoforge.NeoForgeModelData;
import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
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
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import net.neoforged.neoforge.client.model.quad.QuadTransforms;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.client.model.standalone.UnbakedStandaloneModel;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import com.enderio.core.platform.client.RenderStateData;
import com.mojang.blaze3d.vertex.PoseStack;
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
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Queues client registrations; {@link NeoForgeClientModBusHooks} replays them in the matching mod-bus events.
 * Game-bus hooks are added to {@link NeoForge#EVENT_BUS} directly.
 */
public final class NeoForgePlatformClient implements PlatformClient {
    static final PendingRegistrations<Runnable> CLIENT_SETUP = new PendingRegistrations<>("client setup tasks");
    static final PendingRegistrations<Consumer<EntityRenderersEvent.RegisterRenderers>> RENDERERS =
        new PendingRegistrations<>("renderers");
    static final PendingRegistrations<Supplier<KeyMapping>> KEY_MAPPINGS = new PendingRegistrations<>("key mappings");
    static final PendingRegistrations<KeyMapping.Category> KEY_MAPPING_CATEGORIES =
        new PendingRegistrations<>("key mapping categories");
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
    static final PendingRegistrations<Consumer<StandaloneModel.Registrar>> STANDALONE_MODELS =
        new PendingRegistrations<>("standalone models");
    static final PendingRegistrations<Consumer<RegisterClientTooltipComponentFactoriesEvent>> TOOLTIP_COMPONENTS =
        new PendingRegistrations<>("client tooltip components");
    static final PendingRegistrations<Consumer<RegisterColorHandlersEvent.BlockTintSources>> BLOCK_TINTS =
        new PendingRegistrations<>("block tint sources");
    static final PendingRegistrations<Consumer<EntityRenderersEvent.AddLayers>> RENDER_LAYERS =
        new PendingRegistrations<>("render layers");
    static final PendingRegistrations<Consumer<RegisterRenderStateModifiersEvent>> RENDER_STATE_MODIFIERS =
        new PendingRegistrations<>("render state modifiers");
    static final PendingRegistrations<Consumer<RegisterParticleProvidersEvent>> PARTICLE_PROVIDERS =
        new PendingRegistrations<>("particle providers");
    static final PendingRegistrations<Consumer<RegisterParticleGroupsEvent>> PARTICLE_GROUPS =
        new PendingRegistrations<>("particle groups");
    static final PendingRegistrations<Consumer<RegisterPictureInPictureRenderersEvent>> PIP_RENDERERS =
        new PendingRegistrations<>("picture-in-picture renderers");
    static final PendingRegistrations<Consumer<EntityRenderersEvent.RegisterLayerDefinitions>> MODEL_LAYERS =
        new PendingRegistrations<>("model layers");
    static final PendingRegistrations<Consumer<EntityRenderersEvent.CreateSkullModels>> SKULL_MODELS =
        new PendingRegistrations<>("skull models");
    static final PendingRegistrations<Consumer<RegisterGuiLayersEvent>> GUI_LAYERS =
        new PendingRegistrations<>("HUD layers");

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
        KEY_MAPPINGS.add(() -> keyMapping);
    }

    @Override
    public void registerKeyMapping(Supplier<KeyMapping> keyMapping) {
        KEY_MAPPINGS.add(keyMapping);
    }

    @Override
    public void registerKeyMappingCategory(KeyMapping.Category category) {
        KEY_MAPPING_CATEGORIES.add(category);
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
        IItemDecorator adapted = decorator::render;
        ITEM_DECORATORS.add(event -> event.register(item.get(), adapted));
    }

    // region Models and model data

    @Override
    public EnderModelData getModelData(BlockAndTintGetter level, BlockPos pos) {
        return NeoForgeModelData.unwrap(level.getModelData(pos));
    }

    @Override
    public StandaloneModel<BlockStateModelPart> standaloneBlockModelPart(Identifier modelId) {
        return new NeoForgeStandaloneModel<>(modelId, SimpleUnbakedStandaloneModel.simpleModelWrapper(modelId));
    }

    @Override
    public StandaloneModel<QuadCollection> standaloneQuadCollection(Identifier modelId) {
        return new NeoForgeStandaloneModel<>(modelId, SimpleUnbakedStandaloneModel.quadCollection(modelId));
    }

    @Override
    public void onRegisterStandaloneModels(Consumer<StandaloneModel.Registrar> callback) {
        STANDALONE_MODELS.add(callback);
    }

    /**
     * Registers the models the callbacks list in {@code event}.
     */
    static void registerStandaloneModels(ModelEvent.RegisterStandalone event) {
        STANDALONE_MODELS.replay(callback -> callback.accept(model -> ((NeoForgeStandaloneModel<?>) model).register(event)));
    }

    private record NeoForgeStandaloneModel<T>(Identifier modelId, StandaloneModelKey<T> key,
        UnbakedStandaloneModel<T> unbaked) implements StandaloneModel<T> {

        NeoForgeStandaloneModel(Identifier modelId, UnbakedStandaloneModel<T> unbaked) {
            this(modelId, new StandaloneModelKey<>(modelId::toString), unbaked);
        }

        void register(ModelEvent.RegisterStandalone event) {
            event.register(key, unbaked);
        }

        @Override
        @Nullable
        public T get() {
            return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        }
    }

    // endregion

    // region Quads

    @Override
    public BakedQuad copyQuad(BakedQuad quad, long packedUV0, long packedUV1, long packedUV2, long packedUV3,
        Direction direction, BakedQuad.MaterialInfo materialInfo) {
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), packedUV0,
            packedUV1, packedUV2, packedUV3, direction, materialInfo, quad.bakedNormals(), quad.bakedColors());
    }

    @Override
    public BakedQuad transformQuad(BakedQuad quad, Transformation transformation) {
        return QuadTransforms.applyTransformation(quad, transformation);
    }

    @Override
    public BakedQuad colorQuad(BakedQuad quad, int argb) {
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
            quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
            quad.materialInfo(), quad.bakedNormals(), BakedColors.of(argb));
    }

    @Override
    public BakedQuad createQuad(Vector3fc position0, Vector3fc position1, Vector3fc position2, Vector3fc position3,
        long packedUV0, long packedUV1, long packedUV2, long packedUV3, Direction direction,
        BakedQuad.MaterialInfo materialInfo, Vector3fc normal) {
        return new BakedQuad(position0, position1, position2, position3, packedUV0, packedUV1, packedUV2, packedUV3,
            direction, materialInfo, BakedNormals.of(BakedNormals.pack(normal)), BakedColors.DEFAULT);
    }

    // endregion

    // region Rendering registrations

    @Override
    public <T extends TooltipComponent> void registerTooltipComponent(Class<T> type,
        Function<? super T, ? extends ClientTooltipComponent> factory) {
        TOOLTIP_COMPONENTS.add(event -> event.register(type, factory));
    }

    @Override
    public void registerBlockTintSources(List<BlockTintSource> tintSources,
        Collection<? extends Supplier<? extends Block>> blocks) {
        BLOCK_TINTS.add(event -> event.register(tintSources, blocks.stream().map(Supplier::get).toArray(Block[]::new)));
    }

    @Override
    public void registerPlayerRenderLayer(
        Function<? super AvatarRenderer<AbstractClientPlayer>, ? extends RenderLayer<AvatarRenderState, PlayerModel>> factory) {
        RENDER_LAYERS.add(event -> {
            for (PlayerModelType skin : PlayerModelType.values()) {
                AvatarRenderer<AbstractClientPlayer> playerRenderer = event.getPlayerRenderer(skin);
                if (playerRenderer != null) {
                    playerRenderer.addLayer(factory.apply(playerRenderer));
                }
            }
        });
    }

    @Override
    public void registerAvatarRenderStateModifier(BiConsumer<? super Avatar, ? super AvatarRenderState> modifier) {
        RENDER_STATE_MODIFIERS.add(event -> event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState renderState) {
                modifier.accept(avatar, renderState);
            }
        }));
    }

    @Override
    public <T extends ParticleOptions> void registerParticleProvider(Supplier<? extends ParticleType<T>> type,
        Function<SpriteSet, ? extends ParticleProvider<T>> factory) {
        PARTICLE_PROVIDERS.add(event -> event.registerSpriteSet(type.get(), factory::apply));
    }

    @Override
    public void registerParticleGroup(ParticleRenderType renderType, Function<ParticleEngine, ParticleGroup<?>> factory) {
        PARTICLE_GROUPS.add(event -> event.register(renderType, factory));
    }

    @Override
    public <T extends PictureInPictureRenderState> void registerPictureInPictureRenderer(Class<T> stateClass,
        Supplier<PictureInPictureRenderer<T>> factory) {
        PIP_RENDERERS.add(event -> event.register(stateClass, factory));
    }

    @Override
    public void registerModelLayer(ModelLayerLocation location, Supplier<LayerDefinition> definition) {
        MODEL_LAYERS.add(event -> event.registerLayerDefinition(location, definition));
    }

    @Override
    public void registerSkullModel(SkullBlock.Type type, ModelLayerLocation location,
        Function<ModelPart, SkullModelBase> factory, @Nullable Identifier texture) {
        SKULL_MODELS.add(event -> event.registerSkullModel(type, location, factory, texture));
    }

    @Override
    public void registerHudLayer(HudLayer.Vanilla above, Identifier id, HudLayer layer) {
        Identifier vanillaId = switch (above) {
        case CROSSHAIR -> VanillaGuiLayers.CROSSHAIR;
        };
        GUI_LAYERS.add(event -> event.registerAbove(vanillaId, id, layer::render));
    }

    @Override
    public <T> void registerLevelRenderer(Identifier id, LevelRenderExtractor<T> extractor,
        LevelRenderSubmitter<T> submitter) {
        ContextKey<T> key = new ContextKey<>(id);
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, event -> event.getRenderState()
            .setRenderData(key, extractor.extract(event.getLevel(), event.getCamera(), event.getDeltaTracker())));
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, event -> {
            T data = event.getLevelRenderState().getRenderData(key);
            if (data != null) {
                submitter.submit(data, event.getPoseStack(), event.getSubmitNodeCollector(),
                    event.getLevelRenderState());
            }
        });
    }

    @Override
    public void registerBlockOutlineRenderer(BlockOutlineExtractor extractor) {
        NeoForge.EVENT_BUS.addListener(ExtractBlockOutlineRenderStateEvent.class, event -> {
            BlockOutlineSubmitter submitter = extractor.extract(event.getLevel(), event.getBlockPos(),
                event.getHitResult());
            if (submitter != null) {
                event.addCustomRenderer(submitter::submit);
            }
        });
    }

    // endregion

    // region Input and tooltips

    @Override
    public void onMouseScroll(MouseScrollHandler handler) {
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseScrollingEvent.class, event -> {
            if (handler.onScroll(event.getScrollDeltaX(), event.getScrollDeltaY())) {
                event.setCanceled(true);
            }
        });
    }

    @Override
    public void onMovementInputUpdate(BiConsumer<Player, ClientInput> callback) {
        NeoForge.EVENT_BUS.addListener(MovementInputUpdateEvent.class,
            event -> callback.accept(event.getEntity(), event.getInput()));
    }

    @Override
    public void onItemTooltip(ItemTooltipCallback callback) {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class,
            event -> callback.onTooltip(event.getItemStack(), event.getContext(), event.getEntity(), event.getToolTip()));
    }

    // endregion

    // region Screens and fluid appearance

    @Override
    public void pushScreenLayer(Screen screen) {
        Minecraft.getInstance().gui.pushScreenLayer(screen);
    }

    @Override
    public void popScreenLayer() {
        Minecraft.getInstance().gui.popScreenLayer();
    }

    @Override
    public OptionalInt fluidTint(Fluid fluid) {
        var tintSource = fluidModel(fluid).fluidTintSource();
        return tintSource != null ? OptionalInt.of(tintSource.color(fluid.defaultFluidState())) : OptionalInt.empty();
    }

    @Override
    public OptionalInt fluidTint(FluidStack stack) {
        var tintSource = fluidModel(stack.getFluid()).fluidTintSource();
        return tintSource != null ? OptionalInt.of(tintSource.colorAsStack(stack)) : OptionalInt.empty();
    }

    private static net.minecraft.client.renderer.block.FluidModel fluidModel(Fluid fluid) {
        return Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
    }

    // endregion

    // region Loader extensions of vanilla rendering

    @Override
    public void collectParts(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
        RandomSource random, List<BlockStateModelPart> parts) {
        model.collectParts(level, pos, state, random, parts);
    }

    @Override
    public boolean hasMaterialFlag(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
        int flag) {
        return model.hasMaterialFlag(level, pos, state, flag);
    }

    @Override
    public BakedQuad.MaterialInfo materialInfo(BakedQuad.@Nullable MaterialInfo template, TextureAtlasSprite sprite,
        ChunkSectionLayer layer, RenderType itemRenderType, RenderType itemGlintRenderType,
        RenderType itemGlintSpecialRenderType, int tintIndex, @Nullable Direction shadeDirectionOverride,
        int lightEmission) {
        return new BakedQuad.MaterialInfo(sprite, layer, itemRenderType, itemGlintRenderType, itemGlintSpecialRenderType,
            tintIndex, shadeDirectionOverride, lightEmission, template == null || template.ambientOcclusion());
    }

    @Override
    public void submitMultiLayerBlockModel(SubmitNodeCollector collector, PoseStack poseStack,
        List<BlockStateModelPart> parts, boolean translucent, int[] tints, int lightCoords, int overlayCoords,
        int outlineColor) {
        collector.submitMultiLayerBlockModel(poseStack, parts, translucent, tints, lightCoords, overlayCoords,
            outlineColor);
    }

    @Override
    public void submitPictureInPicture(GuiGraphicsExtractor graphics, PictureInPictureRenderState state) {
        graphics.submitPictureInPictureRenderState(state);
    }

    @Override
    @Nullable
    public ScreenRectangle currentScissor(GuiGraphicsExtractor graphics) {
        return graphics.peekScissorStack();
    }

    @Override
    public void setItemTooltipForNextFrame(GuiGraphicsExtractor graphics, Font font, List<Component> lines,
        Optional<TooltipComponent> image, ItemStack stack, int mouseX, int mouseY) {
        graphics.setTooltipForNextFrame(font, lines, image, stack, mouseX, mouseY);
    }

    @Override
    public <T> RenderStateData<T> renderStateData(Identifier id) {
        ContextKey<T> key = new ContextKey<>(id);
        return new RenderStateData<>() {
            @Override
            @Nullable
            public T get(EntityRenderState state) {
                return state.getRenderData(key);
            }

            @Override
            public void set(EntityRenderState state, @Nullable T value) {
                state.setRenderData(key, value);
            }
        };
    }

    @Override
    public boolean shouldRenderFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighbor,
        Direction direction) {
        return Block.shouldRenderFace(level, pos, state, neighbor, direction);
    }

    // endregion
}
