package com.enderio.core.platform.fabric.client.model;

import com.enderio.core.platform.client.ClientServices;
import com.mojang.blaze3d.platform.Transparency;
import com.mojang.math.Quadrant;
import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.Constant;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.item.CompositeModel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * NeoForge's {@code neoforge:fluid_container} item model (bucket with the fluid's texture in a mask) on Fabric,
 * registered as {@code endercore:fluid_container} (isolation rule 3; Ender IO's Fabric build rewrites the type and
 * NeoForge's mask texture id). Same JSON and layering as NeoForge's {@code DynamicFluidContainerModel}: the base
 * texture as a generated item layer, the fluid's still texture cut to the shape of the {@code fluid} mask (tinted
 * with the fluid's tint), then the cover; the mask quads are built as NeoForge does.
 * <p>
 * Differences: the fluid always comes from the model's {@code fluid} (NeoForge reads a filled container's contents;
 * Ender IO only uses this for buckets), and emissive fluids use vanilla's light emission instead of NeoForge's unlit
 * render types.
 */
public final class FabricFluidContainerItemModel implements ItemModel {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath("endercore", "fluid_container");

    private static final Transformation FLUID_TRANSFORM = new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1.002f), new Quaternionf());
    private static final Transformation COVER_TRANSFORM = new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1.004f), new Quaternionf());
    private static final ModelDebugName DEBUG_NAME = () -> "FabricFluidContainerItemModel";

    private final Unbaked unbaked;
    private final BakingContext context;
    private final Matrix4fc transformation;
    private final ItemTransforms itemTransforms;
    private final Map<Fluid, ItemModel> cache = new IdentityHashMap<>();

    private FabricFluidContainerItemModel(Unbaked unbaked, BakingContext context, Matrix4fc transformation) {
        this.unbaked = unbaked;
        this.context = context;
        this.transformation = transformation;
        this.itemTransforms = context.blockModelBaker().getModel(ItemModelGenerator.GENERATED_ITEM_MODEL_ID).getTopTransforms();
    }

    @Override
    public void update(ItemStackRenderState renderState, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext displayContext,
        @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        // Baked lazily: the fluid models of this reload are only known once the reload has finished.
        cache.computeIfAbsent(unbaked.fluid(), this::bakeForFluid)
            .update(renderState, stack, resolver, displayContext, level, owner, seed);
    }

    private ItemModel bakeForFluid(Fluid fluid) {
        ModelBaker baker = context.blockModelBaker();
        var materials = baker.materials();
        Textures textures = unbaked.textures();

        Material.@Nullable Baked base = textures.base().map(m -> materials.get(m, DEBUG_NAME)).orElse(null);
        Material.@Nullable Baked fluidMaterial = fluid != Fluids.EMPTY
            ? Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState()).stillMaterial()
            : null;
        Material.@Nullable Baked cover = textures.cover().isPresent() && (!unbaked.coverIsMask() || base != null)
            ? materials.get(textures.cover().get(), DEBUG_NAME) : null;
        Material.@Nullable Baked particle = textures.particle().map(m -> materials.get(m, DEBUG_NAME)).orElse(null);
        if (particle == null) particle = fluidMaterial;
        if (particle == null) particle = base;
        if (particle == null && !unbaked.coverIsMask()) particle = cover;

        FluidVariant variant = FluidVariant.of(fluid);
        ModelState state = BlockModelRotation.IDENTITY;
        if (unbaked.flipGas() && fluid != Fluids.EMPTY && FluidVariantAttributes.isLighterThanAir(variant)) {
            state = NeoForgeTransforms.compose(state, new Transformation(null, new Quaternionf(0, 0, 1, 0), null, null));
        }

        ModelRenderProperties properties = new ModelRenderProperties(false, particle, itemTransforms);
        List<ItemModel> layers = new ArrayList<>();
        if (textures.base().isPresent()) {
            layers.add(new Layer(List.of(), generatedLayer(baker, textures.base().get(), state), properties, transformation));
        }

        if (textures.fluid().isPresent() && fluidMaterial != null) {
            boolean emissive = unbaked.applyFluidLuminosity() && FluidVariantAttributes.getLuminance(variant) > 0;
            boolean translucent = !unbaked.forceOpaqueFluid()
                && (fluidMaterial.forceTranslucent() || fluidMaterial.sprite().transparency().hasTranslucent());
            BakedQuad.MaterialInfo info = baker.interner().materialInfo(BakedQuad.MaterialInfo.of(fluidMaterial,
                translucent ? Transparency.TRANSLUCENT : Transparency.TRANSPARENT, 0, emissive ? Direction.UP : null,
                emissive ? 15 : 0));
            Material.Baked mask = materials.get(textures.fluid().get(), DEBUG_NAME);
            int tint = ARGB.opaque(ClientServices.CLIENT.fluidTint(fluid).orElse(-1));
            layers.add(new Layer(List.of(new Constant(tint)),
                maskQuads(baker, textures.fluid().get(), mask, info, NeoForgeTransforms.compose(state, FLUID_TRANSFORM)), properties, transformation));
        }

        if (cover != null) {
            Material.Baked sprite = unbaked.coverIsMask() ? base : cover;
            BakedQuad.MaterialInfo info = baker.interner().materialInfo(BakedQuad.MaterialInfo.of(sprite,
                sprite.sprite().transparency(), -1, null, 0));
            layers.add(new Layer(List.of(),
                maskQuads(baker, textures.cover().get(), cover, info, NeoForgeTransforms.compose(state, COVER_TRANSFORM)), properties, transformation));
        }

        return new CompositeModel(layers);
    }

    /** Vanilla's generated item geometry (front, back and edge faces) for one texture. */
    private static QuadCollection generatedLayer(ModelBaker baker, Material texture, ModelState state) {
        TextureSlots slots = new TextureSlots.Resolver()
            .addLast(new TextureSlots.Data.Builder().addTexture("layer0", texture).build())
            .resolve(DEBUG_NAME);
        return new ItemModelGenerator().geometry().bake(slots, baker, state, DEBUG_NAME);
    }

    /**
     * NeoForge's {@code UnbakedElementsHelper#bakeItemMaskQuads}: front and back quads only over the mask's opaque
     * pixels (merged into rectangles), textured with {@code output}; the side faces are vanilla's generated ones of
     * the mask (untinted, with the mask texture, as on NeoForge).
     */
    private static QuadCollection maskQuads(ModelBaker baker, Material maskLocation, Material.Baked mask, BakedQuad.MaterialInfo output,
        ModelState state) {
        ModelBaker.Interner interner = baker.interner();
        QuadCollection.Builder builder = new QuadCollection.Builder();
        BakedQuad.MaterialInfo maskInfo = interner.materialInfo(BakedQuad.MaterialInfo.of(mask, mask.sprite().transparency(), -1, null, 0));
        TextureSlots slots = new TextureSlots.Resolver()
            .addLast(new TextureSlots.Data.Builder().addTexture("layer0", maskLocation).build())
            .resolve(DEBUG_NAME);
        for (BakedQuad quad : new ItemModelGenerator().geometry().bake(slots, baker, state, DEBUG_NAME).getAll()) {
            if (quad.direction() != Direction.NORTH && quad.direction() != Direction.SOUTH) {
                builder.addUnculledFace(new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                    quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(), maskInfo));
            }
        }

        SpriteContents contents = mask.sprite().contents();
        int width = contents.width();
        int height = contents.height();
        BitSet bits = new BitSet(width * height);
        contents.getUniqueFrames().forEach(frame -> {
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    if (!contents.isTransparent(frame, x, y)) {
                        bits.set(x + y * width);
                    }
                }
            }
        });

        for (int y = 0; y < height; y++) {
            int xStart = -1;
            for (int x = 0; x <= width; x++) {
                boolean opaque = x < width && bits.get(x + y * width);
                if (opaque && xStart == -1) {
                    xStart = x;
                } else if (!opaque && xStart != -1) {
                    // The run [xStart, x) is over: expand it down as far as every pixel below is opaque too.
                    int yEnd = y + 1;
                    expand:
                    for (; yEnd < height; yEnd++) {
                        for (int x2 = xStart; x2 < x; x2++) {
                            if (!bits.get(x2 + yEnd * width)) {
                                break expand;
                            }
                        }
                    }
                    for (int i = xStart; i < x; i++) {
                        for (int j = y; j < yEnd; j++) {
                            bits.clear(i + j * width);
                        }
                    }

                    Vector3f from = new Vector3f(16 * xStart / (float) width, 16 - 16 * yEnd / (float) height, 7.5F);
                    Vector3f to = new Vector3f(16 * x / (float) width, 16 - 16 * y / (float) height, 8.5F);
                    // FaceBakery.defaultFaceUV for the north and south faces (package-private there).
                    CuboidFace.UVs northUvs = new CuboidFace.UVs(16 - to.x, 16 - to.y, 16 - from.x, 16 - from.y);
                    CuboidFace.UVs southUvs = new CuboidFace.UVs(from.x, 16 - to.y, to.x, 16 - from.y);
                    // As NeoForge: the north UVs on the south face and vice versa.
                    builder.addUnculledFace(FaceBakery.bakeQuad(interner, from, to, northUvs, Quadrant.R0, output, Direction.SOUTH, state, null));
                    builder.addUnculledFace(FaceBakery.bakeQuad(interner, from, to, southUvs, Quadrant.R0, output, Direction.NORTH, state, null));
                    xStart = -1;
                }
            }
        }
        return builder.build();
    }

    /** One layer of quads: what vanilla's {@code CuboidItemModelWrapper} does (its constructor is private). */
    private static final class Layer implements ItemModel {
        private final List<ItemTintSource> tints;
        private final ItemQuads quads;
        private final boolean animated;
        private final Supplier<Vector3fc[]> extents;
        private final ModelRenderProperties properties;
        private final Matrix4fc transformation;

        Layer(List<ItemTintSource> tints, QuadCollection quads, ModelRenderProperties properties, Matrix4fc transformation) {
            this.tints = tints;
            this.quads = ItemQuads.split(quads.getAll());
            this.animated = quads.hasMaterialFlag(BakedQuad.FLAG_ANIMATED);
            List<BakedQuad> all = quads.getAll();
            this.extents = com.google.common.base.Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(all));
            this.properties = properties;
            this.transformation = transformation;
        }

        @Override
        public void update(ItemStackRenderState renderState, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext displayContext,
            @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            renderState.appendModelIdentityElement(this);
            ItemStackRenderState.LayerRenderState layer = renderState.newLayer();
            if (stack.hasFoil()) {
                layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
                renderState.setAnimated();
                renderState.appendModelIdentityElement(ItemStackRenderState.FoilType.STANDARD);
            }

            for (ItemTintSource tint : tints) {
                int color = tint.calculate(stack, level, owner == null ? null : owner.asLivingEntity());
                layer.tintLayers().add(color);
                renderState.appendModelIdentityElement(color);
            }

            layer.setExtents(extents);
            layer.setLocalTransform(transformation);
            properties.applyToLayer(layer, displayContext);
            layer.setQuads(quads);
            if (animated) {
                renderState.setAnimated();
            }
        }
    }

    public record Textures(Optional<Material> particle, Optional<Material> base, Optional<Material> fluid, Optional<Material> cover) {
        public static final Codec<Textures> CODEC = RecordCodecBuilder.<Textures>create(instance -> instance.group(
                Material.CODEC.optionalFieldOf("particle").forGetter(Textures::particle),
                Material.CODEC.optionalFieldOf("base").forGetter(Textures::base),
                Material.CODEC.optionalFieldOf("fluid").forGetter(Textures::fluid),
                Material.CODEC.optionalFieldOf("cover").forGetter(Textures::cover))
            .apply(instance, Textures::new))
            .validate(textures -> textures.particle.isPresent() || textures.base.isPresent() || textures.fluid.isPresent()
                || textures.cover.isPresent()
                ? DataResult.success(textures)
                : DataResult.error(() -> "Fluid container model requires at least one particle, base, fluid or cover texture."));
    }

    /** NeoForge's JSON fields and defaults. */
    public record Unbaked(Textures textures, Fluid fluid, boolean flipGas, boolean coverIsMask, boolean applyFluidLuminosity,
                          boolean forceOpaqueFluid) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Textures.CODEC.fieldOf("textures").forGetter(Unbaked::textures),
                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Unbaked::fluid),
                Codec.BOOL.optionalFieldOf("flip_gas", false).forGetter(Unbaked::flipGas),
                Codec.BOOL.optionalFieldOf("cover_is_mask", true).forGetter(Unbaked::coverIsMask),
                Codec.BOOL.optionalFieldOf("apply_fluid_luminosity", true).forGetter(Unbaked::applyFluidLuminosity),
                Codec.BOOL.optionalFieldOf("force_opaque_fluid", true).forGetter(Unbaked::forceOpaqueFluid))
            .apply(instance, Unbaked::new));

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new FabricFluidContainerItemModel(this, context, transformation);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(ItemModelGenerator.GENERATED_ITEM_MODEL_ID);
        }
    }
}
