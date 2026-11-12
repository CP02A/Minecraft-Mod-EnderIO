package com.enderio.core.platform.client;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.PlatformEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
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

    /**
     * Like {@link #registerKeyMapping(KeyMapping)}, but creates the key mapping only when the loader registers key
     * mappings (NeoForge: in {@code RegisterKeyMappingsEvent}, as NeoForge recommends; Fabric: right away).
     */
    default void registerKeyMapping(Supplier<KeyMapping> keyMapping) {
        registerKeyMapping(keyMapping.get());
    }

    /**
     * Registers a key mapping category (shown in the controls screen) for {@link #registerKeyMapping}.
     */
    void registerKeyMappingCategory(KeyMapping.Category category);

    <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
        Supplier<? extends MenuType<? extends M>> type, MenuScreens.ScreenConstructor<M, U> constructor);

    /**
     * Registers a custom block state model type, used in blockstate files as {@code "type": "<id>"}.
     * <p>
     * The models are plain vanilla {@link BlockStateModel.Unbaked}s; the loader adapts them to its own custom-model
     * interface (NeoForge {@code CustomUnbakedBlockStateModel}, Fabric {@code CustomUnbakedBlockStateModel} from the
     * model loading API), so shared models no longer implement a loader interface. Baked models that need the level
     * implement {@link LevelAwareBlockStateModel}.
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

    // region Models and model data

    /**
     * The {@link EnderModelData} the block entity at {@code pos} provided (see
     * {@link com.enderio.core.platform.EnderModelDataProvider}), as seen by the block model being rendered.
     * NeoForge: from {@code level.getModelData(pos)}; Fabric: {@code level.getBlockEntityRenderData(pos)}.
     *
     * @return the data, or {@link EnderModelData#EMPTY}.
     */
    EnderModelData getModelData(BlockAndTintGetter level, BlockPos pos);

    /**
     * A handle for a block model part loaded and baked with the other models on every resource reload (NeoForge
     * {@code StandaloneModelKey} with {@code SimpleUnbakedStandaloneModel.simpleModelWrapper}, Fabric extra models).
     * Register it in an {@link #onRegisterStandaloneModels} callback.
     */
    StandaloneModel<BlockStateModelPart> standaloneBlockModelPart(Identifier modelId);

    /**
     * Like {@link #standaloneBlockModelPart}, but baked to a plain quad collection
     * ({@code SimpleUnbakedStandaloneModel.quadCollection}).
     */
    StandaloneModel<QuadCollection> standaloneQuadCollection(Identifier modelId);

    /**
     * Called whenever models are (re)loaded, before baking, to register the standalone models to load. May list
     * resources through {@code Minecraft.getInstance().getResourceManager()}.
     */
    void onRegisterStandaloneModels(Consumer<StandaloneModel.Registrar> callback);

    // endregion

    // region Quads

    // BakedQuad has extra components on some loaders (NeoForge: baked normals and colours), so shared code copies and
    // creates quads through these instead of the record constructor.

    /**
     * Copies {@code quad} with other texture coordinates, direction and material; keeps positions and loader vertex
     * data (NeoForge: baked normals and colours).
     */
    BakedQuad copyQuad(BakedQuad quad, long packedUV0, long packedUV1, long packedUV2, long packedUV3,
        Direction direction, BakedQuad.MaterialInfo materialInfo);

    /**
     * Applies {@code transformation} to the positions (and normals, where the loader stores them) of {@code quad}.
     * The direction is unchanged.
     */
    BakedQuad transformQuad(BakedQuad quad, Transformation transformation);

    /**
     * Replaces the per-vertex colours of {@code quad} with {@code argb} (NeoForge {@code BakedColors.of}).
     */
    BakedQuad colorQuad(BakedQuad quad, int argb);

    /**
     * Creates a quad with default vertex colours and the given (packed) face normal.
     */
    BakedQuad createQuad(Vector3fc position0, Vector3fc position1, Vector3fc position2, Vector3fc position3,
        long packedUV0, long packedUV1, long packedUV2, long packedUV3, Direction direction,
        BakedQuad.MaterialInfo materialInfo, Vector3fc normal);

    // endregion

    // region Rendering registrations

    <T extends TooltipComponent> void registerTooltipComponent(Class<T> type,
        Function<? super T, ? extends ClientTooltipComponent> factory);

    /**
     * Block tint sources (block colours) for the given blocks.
     */
    void registerBlockTintSources(List<BlockTintSource> tintSources, Collection<? extends Supplier<? extends Block>> blocks);

    /**
     * Adds a render layer to the player renderers of every skin model type (not to mannequins). Called on every
     * renderer reload.
     */
    void registerPlayerRenderLayer(
        Function<? super AvatarRenderer<AbstractClientPlayer>, ? extends RenderLayer<AvatarRenderState, PlayerModel>> factory);

    /**
     * Fills extra fields of an avatar (player or mannequin) render state after vanilla extracted it.
     */
    void registerAvatarRenderStateModifier(BiConsumer<? super Avatar, ? super AvatarRenderState> modifier);

    /**
     * Registers a particle provider that uses the particle type's sprites (from {@code particles/<id>.json}).
     */
    <T extends ParticleOptions> void registerParticleProvider(Supplier<? extends ParticleType<T>> type,
        Function<SpriteSet, ? extends ParticleProvider<T>> factory);

    void registerParticleGroup(ParticleRenderType renderType, Function<ParticleEngine, ParticleGroup<?>> factory);

    <T extends PictureInPictureRenderState> void registerPictureInPictureRenderer(Class<T> stateClass,
        Supplier<PictureInPictureRenderer<T>> factory);

    void registerModelLayer(ModelLayerLocation location, Supplier<LayerDefinition> definition);

    void registerSkullModel(SkullBlock.Type type, ModelLayerLocation location, Function<ModelPart, SkullModelBase> factory,
        @Nullable Identifier texture);

    /**
     * Adds a HUD layer right above a vanilla one.
     */
    void registerHudLayer(HudLayer.Vanilla above, Identifier id, HudLayer layer);

    /**
     * Extracts data for custom level geometry while the level render state is extracted, then submits it with the
     * custom geometry (NeoForge {@code ExtractLevelRenderStateEvent} and {@code SubmitCustomGeometryEvent}).
     *
     * @param id identifies the data in the level render state; use the mod's namespace.
     */
    <T> void registerLevelRenderer(Identifier id, LevelRenderExtractor<T> extractor, LevelRenderSubmitter<T> submitter);

    /**
     * Lets a block replace the outline drawn around the block under the cursor (NeoForge
     * {@code ExtractBlockOutlineRenderStateEvent#addCustomRenderer}).
     */
    void registerBlockOutlineRenderer(BlockOutlineExtractor extractor);

    // endregion

    // region Input and tooltips

    /**
     * Mouse wheel scrolled while no screen is open. Return true to consume the scroll (the hotbar does not change).
     */
    void onMouseScroll(MouseScrollHandler handler);

    /**
     * After the local player's movement input was read from the keyboard, before it is applied. The handler may
     * replace {@code input.keyPresses}.
     */
    void onMovementInputUpdate(BiConsumer<Player, ClientInput> callback);

    /**
     * Item tooltip lines are being built; add or change {@code lines}.
     */
    void onItemTooltip(ItemTooltipCallback callback);

    // endregion

    // region Screens and fluid appearance (endercore client helpers)

    /**
     * Opens {@code screen} on top of the current one without closing it (the current screen stays visible below and
     * gets no {@code removed()} call), e.g. for a popup. NeoForge {@code Gui#pushScreenLayer}; Fabric: an endercore
     * mixin into {@code Gui} with the same semantics.
     */
    void pushScreenLayer(Screen screen);

    /**
     * Closes the top screen layer and returns to the one below, or closes the screen if there is no layer below
     * (NeoForge {@code Gui#popScreenLayer}).
     */
    void popScreenLayer();

    /**
     * The raw tint colour of {@code fluid} from its fluid model (may lack alpha), or empty if the model is untinted.
     * NeoForge: the model's {@code FluidTintSource#color(FluidState)}; Fabric: the vanilla {@code BlockTintSource}
     * of the model, applied to the fluid's legacy block state.
     */
    OptionalInt fluidTint(Fluid fluid);

    /**
     * Like {@link #fluidTint(Fluid)} for a (non-empty) stack (NeoForge {@code FluidTintSource#colorAsStack}).
     */
    OptionalInt fluidTint(FluidStack stack);

    // endregion

    @FunctionalInterface
    interface LevelRenderExtractor<T> {
        /**
         * @return the data to submit, or null to submit nothing this frame.
         */
        @Nullable
        T extract(ClientLevel level, Camera camera, DeltaTracker deltaTracker);
    }

    @FunctionalInterface
    interface LevelRenderSubmitter<T> {
        void submit(T data, PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelRenderState);
    }

    @FunctionalInterface
    interface BlockOutlineExtractor {
        /**
         * @return a renderer replacing the outline, or null to keep it.
         */
        @Nullable
        BlockOutlineSubmitter extract(ClientLevel level, BlockPos pos, BlockHitResult hitResult);
    }

    @FunctionalInterface
    interface BlockOutlineSubmitter {
        /**
         * @return true if the vanilla outline must not be drawn.
         */
        boolean submit(BlockOutlineRenderState renderState, SubmitNodeCollector collector, PoseStack poseStack,
            LevelRenderState levelRenderState);
    }

    @FunctionalInterface
    interface MouseScrollHandler {
        /**
         * @return true to consume the scroll.
         */
        boolean onScroll(double deltaX, double deltaY);
    }

    @FunctionalInterface
    interface ItemTooltipCallback {
        void onTooltip(ItemStack stack, Item.TooltipContext context, @Nullable Player player, List<Component> lines);
    }
}
