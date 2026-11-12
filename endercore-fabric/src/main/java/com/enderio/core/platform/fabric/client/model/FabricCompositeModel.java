package com.enderio.core.platform.fabric.client.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedModelDeserializer;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * NeoForge's {@code neoforge:composite} block model loader on Fabric: the geometry is the union of the children's
 * geometry, each child baked with its own textures and optional {@code "transform"} (NeoForge's root transform format,
 * {@link NeoForgeTransforms}). The parent, textures, display transforms, ambient occlusion and GUI light are the
 * root's, as on NeoForge.
 * <p>
 * Registered as the Fabric model type {@code endercore:composite} (key {@code "fabric:type"}; isolation rule 3: no
 * {@code neoforge:} id). Ender IO's Fabric build rewrites its models' {@code "loader": "neoforge:composite"} to that
 * key. Children are referenced models or inline models; the parents of both are discovered through
 * {@code ModelDiscoveryMixin} ({@link #dependencies()}), because vanilla only discovers {@code parent} chains.
 * NeoForge's {@code item_render_order} and part visibility are not supported (Ender IO uses neither).
 */
public final class FabricCompositeModel implements UnbakedModel {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath("endercore", "composite");

    private final UnbakedModel root;
    private final Transformation rootTransform;
    private final Map<String, Child> children;

    private FabricCompositeModel(UnbakedModel root, Transformation rootTransform, Map<String, Child> children) {
        this.root = root;
        this.rootTransform = rootTransform;
        this.children = children;
    }

    public static void register() {
        UnbakedModelDeserializer.register(TYPE, FabricCompositeModel::deserialize);
    }

    private static UnbakedModel deserialize(JsonObject json, JsonDeserializationContext context) {
        if (!json.has("children") || !json.get("children").isJsonObject() || json.getAsJsonObject("children").isEmpty()) {
            throw new JsonParseException("Composite model requires a \"children\" element with at least one element.");
        }

        Map<String, Child> children = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("children").entrySet()) {
            children.put(entry.getKey(), switch (entry.getValue()) {
                case JsonPrimitive reference -> new Child(Identifier.parse(reference.getAsString()), null, Transformation.IDENTITY);
                case JsonObject inline -> {
                    JsonObject copy = inline.deepCopy();
                    Transformation transform = NeoForgeTransforms.take(copy);
                    yield new Child(null, parse(copy), transform);
                }
                default -> throw new JsonParseException("Composite child " + entry.getKey() + ": expected a model id or an inline model");
            });
        }

        JsonObject rootJson = json.deepCopy();
        rootJson.remove("fabric:type");
        rootJson.remove("children");
        rootJson.remove("item_render_order");
        rootJson.remove("visibility");
        Transformation rootTransform = NeoForgeTransforms.take(rootJson);
        return new FabricCompositeModel(parse(rootJson), rootTransform, children);
    }

    /** Parses a model through Fabric's dispatcher: vanilla's cuboid model, or another registered model type. */
    private static UnbakedModel parse(JsonObject json) {
        return UnbakedModelDeserializer.deserialize(new StringReader(json.toString()));
    }

    /** The models the children need: references and the parents of inline children. */
    public Set<Identifier> dependencies() {
        Set<Identifier> dependencies = new LinkedHashSet<>();
        for (Child child : children.values()) {
            if (child.reference() != null) {
                dependencies.add(child.reference());
            } else if (child.inline() != null && child.inline().parent() != null) {
                dependencies.add(child.inline().parent());
            }
        }
        return dependencies;
    }

    @Override
    public @Nullable Boolean ambientOcclusion() {
        return root.ambientOcclusion();
    }

    @Override
    public @Nullable GuiLight guiLight() {
        return root.guiLight();
    }

    @Override
    public @Nullable ItemTransforms transforms() {
        return root.transforms();
    }

    @Override
    public TextureSlots.Data textureSlots() {
        return root.textureSlots();
    }

    @Override
    public @Nullable Identifier parent() {
        return root.parent();
    }

    @Override
    public UnbakedGeometry geometry() {
        return this::bake;
    }

    private QuadCollection bake(TextureSlots textureSlots, ModelBaker baker, ModelState state, ModelDebugName debugName) {
        ModelState rootState = NeoForgeTransforms.compose(state, rootTransform);
        QuadCollection.Builder quads = new QuadCollection.Builder();
        for (Map.Entry<String, Child> entry : children.entrySet()) {
            Child child = entry.getValue();
            ModelState childState = NeoForgeTransforms.compose(rootState, child.transform());
            ModelDebugName childName = () -> debugName.debugName() + "_" + entry.getKey();
            if (child.reference() != null) {
                ResolvedModel model = baker.getModel(child.reference());
                quads.addAll(model.bakeTopGeometry(model.getTopTextureSlots(), baker, childState));
            } else {
                quads.addAll(bakeInline(child.inline(), baker, childState, childName));
            }
        }
        return quads.build();
    }

    /** What NeoForge's {@code ModelBaker#resolveInlineModel} + {@code bakeTopGeometry} do for an inline child. */
    private static QuadCollection bakeInline(UnbakedModel inline, ModelBaker baker, ModelState state, ModelDebugName name) {
        @Nullable ResolvedModel parent = inline.parent() != null ? baker.getModel(inline.parent()) : null;
        TextureSlots.Resolver slots = new TextureSlots.Resolver().addLast(inline.textureSlots());
        for (ResolvedModel model = parent; model != null; model = model.parent()) {
            slots.addLast(model.wrapped().textureSlots());
        }

        UnbakedGeometry geometry = inline.geometry();
        if (geometry == null && parent != null) {
            geometry = parent.getTopGeometry();
        }
        return geometry == null ? QuadCollection.EMPTY : geometry.bake(slots.resolve(name), baker, state, name);
    }

    private record Child(@Nullable Identifier reference, @Nullable UnbakedModel inline, Transformation transform) {
    }
}
