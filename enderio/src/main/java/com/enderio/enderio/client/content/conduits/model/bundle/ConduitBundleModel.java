package com.enderio.enderio.client.content.conduits.model.bundle;

import com.enderio.core.common.util.Area;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.model.ConduitModelModifier;
import com.enderio.enderio.client.content.conduits.ConduitFacadeColor;
import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.client.content.conduits.model.modifier.ConduitModelModifiers;
import com.enderio.enderio.client.foundation.ClientSprites;
import com.enderio.enderio.client.foundation.model.Quads;
import com.enderio.enderio.content.conduits.OffsetHelper;
import com.mojang.math.Axis;
import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.BOX;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_CONNECTION;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_CONNECTION_BOX;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_CONNECTOR;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_CORE;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_IO_IN;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_IO_IN_OUT;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_IO_OUT;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.CONDUIT_IO_REDSTONE;
import static com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels.modelOf;

/**
 * Block state model of the conduit bundle. Assembles connections, cores and IO markers from the standalone models in
 * {@link com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels}, driven by the
 * {@link ConduitBundleRenderState} in the block entity's model data, and adds the facade's model.
 * <p>
 * Blockstate JSON: {@code {"variants": {"": {"type": "enderio:conduit"}}}}. Replaces the 1.21 {@code enderio:conduit}
 * block model loader and the {@code AddSectionGeometryEvent} facade renderer.
 * <p>
 * Tint indices: 0-15 are dye colours (IO channels), {@link ConduitFacadeColor#FACADE_TINT_OFFSET}+ are the facade's.
 */
public class ConduitBundleModel implements DynamicBlockStateModel {
    public static final Identifier ID = EnderIO.rl("conduit");

    /**
     * Alpha of facades while they are hidden (e.g. while holding a yeta wrench).
     */
    private static final int HIDDEN_FACADE_COLOR = 0x55FFFFFF;

    /**
     * Collects quads per cull face.
     */
    private static final class QuadSink {
        private final QuadCollection.Builder builder = new QuadCollection.Builder();
        private boolean empty = true;

        void add(@Nullable BlockStateModelPart part, Quads.Transform transform, @Nullable Transformation rotation) {
            if (part == null) {
                return;
            }

            for (BakedQuad quad : part.getQuads(null)) {
                builder.addUnculledFace(transform.apply(quad));
                empty = false;
            }

            for (Direction side : Direction.values()) {
                Direction target = rotation == null ? side : Direction.rotate(rotation.getMatrix(), side);
                for (BakedQuad quad : part.getQuads(side)) {
                    builder.addCulledFace(target, transform.apply(quad));
                    empty = false;
                }
            }
        }

        /**
         * Adds quads for one cull face of the unrotated model ({@code null}: unculled), rotated like {@link #add}.
         */
        void addFace(@Nullable Direction side, List<BakedQuad> quads, Quads.Transform transform,
                @Nullable Transformation rotation) {
            for (BakedQuad quad : quads) {
                if (side == null) {
                    builder.addUnculledFace(transform.apply(quad));
                } else {
                    Direction target = rotation == null ? side : Direction.rotate(rotation.getMatrix(), side);
                    builder.addCulledFace(target, transform.apply(quad));
                }
                empty = false;
            }
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
            List<BlockStateModelPart> parts) {
        ModelData data = level.getModelData(pos);
        ConduitBundleRenderState bundleState = data.get(ConduitBundleRenderState.PROPERTY);
        if (bundleState == null) {
            return;
        }

        boolean facadesVisible = ClientFacadeVisibility.areFacadesVisible();
        if (bundleState.hasFacade()) {
            addFacade(level, pos, bundleState.facade(), random, facadesVisible, parts);

            // If the facade should hide the conduits, escape early.
            if (facadesVisible && bundleState.doesFacadeHideConduits()) {
                return;
            }
        }

        QuadSink sink = new QuadSink();
        addConduits(bundleState, random, sink);
        if (!sink.empty) {
            parts.add(new SimpleModelWrapper(sink.builder.build(), true, particleMaterial(level, pos, state)));
        }
    }

    private static void addFacade(BlockAndTintGetter level, BlockPos pos, BlockState facade, RandomSource random,
            boolean visible, List<BlockStateModelPart> parts) {
        BlockStateModel facadeModel = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(facade);
        List<BlockStateModelPart> facadeParts = new ArrayList<>();
        facadeModel.collectParts(level, pos, facade, random, facadeParts);

        Quads.Transform transform = Quads.tintIndex(i -> i < 0 ? i : ConduitFacadeColor.moveTintIndex(i));
        if (!visible) {
            transform = transform.andThen(Quads.color(HIDDEN_FACADE_COLOR))
                    .andThen(quad -> Quads.withMaterial(quad,
                            Quads.withLayer(quad.materialInfo(), ChunkSectionLayer.TRANSLUCENT)));
        }

        for (BlockStateModelPart facadePart : facadeParts) {
            QuadSink sink = new QuadSink();
            sink.add(facadePart, transform, null);
            parts.add(new SimpleModelWrapper(sink.builder.build(), facadePart.useAmbientOcclusion(),
                    facadePart.particleMaterial()));
        }
    }

    private static void addConduits(ConduitBundleRenderState bundleState, RandomSource rand, QuadSink sink) {
        Direction.Axis axis = bundleState.mainAxis();
        Map<Holder<Conduit<?, ?>>, List<Vec3i>> offsets = new HashMap<>();

        for (Direction direction : Direction.values()) {
            boolean isEnd = bundleState.isConnectionEndpoint(direction);
            Transformation rotationTransformation = rotateTransformation(direction);
            Quads.Transform rotation = Quads.transform(rotationTransformation);

            if (isEnd) {
                sink.add(modelOf(CONDUIT_CONNECTOR), rotation, rotationTransformation);
            }

            var connectedTypes = bundleState.getConnectedConduits(direction);
            for (int i = 0; i < connectedTypes.size(); i++) {
                Holder<Conduit<?, ?>> conduit = connectedTypes.get(i);
                CompoundTag extraWorldData = bundleState.getExtraWorldData(conduit);

                Vec3i offset = OffsetHelper.translationFor(direction.getAxis(),
                        OffsetHelper.offsetConduit(i, connectedTypes.size()));
                offsets.computeIfAbsent(conduit, ignored -> new ArrayList<>()).add(offset);
                Quads.Transform rotationTranslation = rotation
                        .andThen(Quads.transform(translateTransformation(offset)));
                sink.add(modelOf(CONDUIT_CONNECTION),
                        Quads.retexture(ClientSprites.block(bundleState.getTexture(conduit))).andThen(rotationTranslation),
                        rotationTransformation);

                ConduitModelModifier conduitModelModifier = ConduitModelModifiers.getModifier(conduit.value().type());
                if (conduitModelModifier != null) {
                    // Like the 1.21 model: ask for every cull face of the unrotated connection (and unculled quads).
                    sink.addFace(null, conduitModelModifier.createConnectionQuads(conduit, extraWorldData, null,
                            direction, rand), rotationTranslation, rotationTransformation);
                    for (Direction side : Direction.values()) {
                        sink.addFace(side, conduitModelModifier.createConnectionQuads(conduit, extraWorldData, side,
                                direction, rand), rotationTranslation, rotationTransformation);
                    }
                }

                if (isEnd) {
                    sink.add(modelOf(CONDUIT_CONNECTION_BOX), rotationTranslation, rotationTransformation);

                    var connectionState = bundleState.getConnectionState(direction, conduit);
                    if (connectionState != null) {
                        Quads.Transform color = rotationTranslation.andThen(
                                channelColors(connectionState.inputChannel(), connectionState.outputChannel()));

                        Identifier model = null;
                        if (connectionState.canInput() && connectionState.canOutput()) {
                            model = CONDUIT_IO_IN_OUT;
                        } else if (connectionState.canInput()) {
                            model = CONDUIT_IO_IN;
                        } else if (connectionState.canOutput()) {
                            model = CONDUIT_IO_OUT;
                        }

                        if (model != null) {
                            sink.add(modelOf(model), color, rotationTransformation);
                        }

                        // TODO: Need support for dual-color redstone control.
                        if (connectionState.isRedstoneSensitive()) {
                            sink.add(modelOf(CONDUIT_IO_REDSTONE),
                                    rotationTranslation.andThen(channelColors(null, connectionState.redstoneChannel())),
                                    rotationTransformation);
                        }
                    }
                }
            }
        }

        var allTypes = bundleState.conduits();
        @Nullable
        Area box = null;
        Map<Holder<Conduit<?, ?>>, Integer> notRendered = new HashMap<>();
        List<Holder<Conduit<?, ?>>> rendered = new ArrayList<>();
        for (int i = 0; i < allTypes.size(); i++) {
            var type = allTypes.get(i);
            @Nullable
            List<Vec3i> offsetsForType = offsets.get(type);
            if (offsetsForType != null) {
                // all are pointing to the same xyz reference meaning that we can draw the core
                if (offsetsForType.stream().distinct().count() == 1) {
                    rendered.add(type);
                } else {
                    if (box == null) {
                        box = new Area(offsetsForType.toArray(new Vec3i[0]));
                    } else {
                        offsetsForType.forEach(box::makeContain);
                    }
                }
            } else {
                notRendered.put(type, i);
            }
        }

        Set<Vec3i> duplicateFinder = new HashSet<>();
        // rendered have only one distinct pos, so I can safely assume get(0) is valid
        List<Vec3i> duplicatePositions = rendered.stream()
                .map(offsets::get)
                .map(List::getFirst)
                .filter(n -> !duplicateFinder.add(n))
                .toList();
        for (Vec3i duplicatePosition : duplicatePositions) {
            if (box == null) {
                box = new Area(duplicatePosition);
            } else {
                box.makeContain(duplicatePosition);
            }
        }

        for (Holder<Conduit<?, ?>> toRender : rendered) {
            List<Vec3i> offsetsForType = offsets.get(toRender);
            if (box == null || !box.contains(offsetsForType.getFirst())) {
                addCore(bundleState, toRender, offsetsForType.getFirst(), sink);
            }
        }

        if (box != null) {
            for (Map.Entry<Holder<Conduit<?, ?>>, Integer> notRenderedEntry : notRendered.entrySet()) {
                Vec3i offset = OffsetHelper.translationFor(axis,
                        OffsetHelper.offsetConduit(notRenderedEntry.getValue(), allTypes.size()));
                if (!box.contains(offset)) {
                    addCore(bundleState, notRenderedEntry.getKey(), offset, sink);
                }
            }

            sink.add(modelOf(BOX), boxTexture(box.size())
                    .andThen(Quads.transform(translateTransformation(box.getMin()))), null);
        } else {
            for (Map.Entry<Holder<Conduit<?, ?>>, Integer> notRenderedEntry : notRendered.entrySet()) {
                addCore(bundleState, notRenderedEntry.getKey(), OffsetHelper.translationFor(axis,
                        OffsetHelper.offsetConduit(notRenderedEntry.getValue(), allTypes.size())), sink);
            }
        }
    }

    private static void addCore(ConduitBundleRenderState bundleState, Holder<Conduit<?, ?>> conduit, Vec3i offset,
            QuadSink sink) {
        sink.add(modelOf(CONDUIT_CORE), Quads.retexture(ClientSprites.block(bundleState.getTexture(conduit)))
                .andThen(Quads.transform(translateTransformation(offset))), null);
    }

    /**
     * Maps the IO model tint indices (0 = extract, 1 = insert) to dye colour tint indices.
     */
    private static Quads.Transform channelColors(@Nullable DyeColor insert, @Nullable DyeColor extract) {
        return Quads.tintIndex(tint -> {
            if (tint == 0 && extract != null) {
                return extract.ordinal();
            } else if (tint == 1 && insert != null) {
                return insert.ordinal();
            }
            return tint;
        });
    }

    /**
     * Scales the 1x1x1 box model to cover several conduit offsets.
     */
    private static Quads.Transform boxTexture(Vec3i toSize) {
        return Quads.transform(new Transformation(null, null, new Vector3f(toSize.getX(), toSize.getY(), toSize.getZ()), null))
                .andThen(Quads.transform(new Transformation(new Vector3f(6.5f / 16, 6.5f / 16, 6.5f / 16), null, null, null)));
    }

    /**
     * @param toDirection the Direction you want to transform to from the Bottom as base
     * @param toTransform the Direction to follow the same Transformation as bottom -> toDirection
     * @return the Direction toTransform was transformed to
     */
    @Nullable
    public static Direction rotateDirection(Direction toDirection, @Nullable Direction toTransform) {
        if (toTransform == null) {
            return null;
        }

        return switch (toDirection) {
        case DOWN -> toTransform;
        case UP -> toTransform.getClockWise(Direction.Axis.Z).getClockWise(Direction.Axis.Z);
        case NORTH -> toTransform.getCounterClockWise(Direction.Axis.X);
        case SOUTH -> toTransform.getClockWise(Direction.Axis.X);
        case WEST -> toTransform.getCounterClockWise(Direction.Axis.Z);
        case EAST -> toTransform.getClockWise(Direction.Axis.Z);
        };
    }

    public static Transformation rotateTransformation(Direction toDirection) {
        Quaternionf quaternion = new Quaternionf();
        switch (toDirection) {
        case UP -> quaternion.mul(Axis.ZP.rotationDegrees(180));
        case NORTH -> quaternion.mul(Axis.XP.rotationDegrees(90));
        case SOUTH -> quaternion.mul(Axis.XN.rotationDegrees(90));
        case WEST -> quaternion.mul(Axis.ZN.rotationDegrees(90));
        case EAST -> quaternion.mul(Axis.ZP.rotationDegrees(90));
        default -> {
        }
        }
        Transformation transformation = new Transformation(null, quaternion, null, null);
        return transformation.applyOrigin(new Vector3f(.5f, .5f, .5f));
    }

    private static Transformation translateTransformation(Vec3i offset) {
        return new Transformation(scale(offset, 3 / 16f), null, null, null);
    }

    private static Transformation translateTransformation(Vector3f offset) {
        return new Transformation(offset, null, null, null);
    }

    private static Vector3f scale(Vec3i vector, float scaler) {
        return new Vector3f(vector.getX() * scaler, vector.getY() * scaler, vector.getZ() * scaler);
    }

    @Override
    public Material.Baked particleMaterial() {
        return new Material.Baked(ClientSprites.missing(), false);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        ConduitBundleRenderState bundleState = level.getModelData(pos).get(ConduitBundleRenderState.PROPERTY);
        if (bundleState == null) {
            return particleMaterial();
        }

        if (bundleState.hasFacade() && ClientFacadeVisibility.areFacadesVisible()) {
            return Minecraft.getInstance()
                    .getModelManager()
                    .getBlockStateModelSet()
                    .get(bundleState.facade())
                    .particleMaterial(level, pos, bundleState.facade());
        }

        // Shouldn't be called anymore, but sensible fallback to have:
        if (bundleState.conduits().isEmpty()) {
            return particleMaterial();
        }

        return new Material.Baked(ClientSprites.block(bundleState.getTexture(bundleState.conduits().getFirst())), false);
    }

    @Override
    public int materialFlags() {
        // Hidden facades and translucent facade blocks are translucent.
        return BakedQuad.FLAG_TRANSLUCENT;
    }

    public record Unbaked() implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new ConduitBundleModel();
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
