package com.enderio.enderio.datagen.client.models.item;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.client.content.tools.GliderModels;
import com.enderio.enderio.content.tools.hang_glider.HangGliderItem;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.template.ElementBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

import java.util.function.BiConsumer;

/**
 * The 3D hang glider drawn above a gliding player ({@code ActiveGliderRenderLayer}). {@link GliderModels} loads one
 * standalone model per glider item from {@link GliderModels#modelId}.
 * <p>
 * Model space, as placed by the render layer and {@code EnderIOSelfClientIntegration} (scale 1.5, centred like an item
 * model): +y runs along the player's body towards the head (the nose of the glider is ahead of the head), +z points
 * out of the player's back (the wings are above the back while gliding), x runs across the shoulders. The shape: two
 * delta wing halves that meet at a keel tube and droop towards their tips, and an A-frame (two struts and a control
 * bar) that reaches down from the keel to the player's chest.
 */
public final class GliderModels3D {

    public static final TextureSlot WING = TextureSlot.create("wing");
    public static final TextureSlot FRAME = TextureSlot.create("frame");

    // Keel position (wings meet here) and wing span/length in model units.
    private static final float KEEL_X = 8;
    private static final float KEEL_Z = 8;
    private static final float WING_BOTTOM = -3;
    private static final float WING_TOP = 29;
    private static final float WING_DROOP = 20;

    // Control bar in front of the player's chest and the A-frame struts from its ends up to the keel.
    private static final float BAR_Y = 9;
    private static final float STRUT_LENGTH = 13;
    private static final float STRUT_ANGLE = 35.26f;

    // The triangle in item/glider_wing.png (pixels 2..13, 1..12): vertical edge on the right, tip at the top right.
    private static final float WING_U1 = 2, WING_V1 = 1, WING_U2 = 14, WING_V2 = 13;
    // A plain grey pixel of item/glider_wing.png for the tubes.
    private static final float FRAME_U1 = 11, FRAME_V1 = 2, FRAME_U2 = 12, FRAME_V2 = 3;

    public static final ExtendedModelTemplate TEMPLATE = ExtendedModelTemplateBuilder.builder()
        .requiredTextureSlot(WING)
        .requiredTextureSlot(FRAME)
        .requiredTextureSlot(TextureSlot.PARTICLE)
        .ambientOcclusion(false)
        // Left wing (low x): the texture as is from +z, mirrored on the back so both sides line up.
        .element(e -> e.from(KEEL_X - 16, WING_BOTTOM, KEEL_Z)
            .to(KEEL_X, WING_TOP, KEEL_Z)
            .rotation(r -> r.origin(KEEL_X, WING_BOTTOM, KEEL_Z).singleAxis(Direction.Axis.Y, -WING_DROOP))
            .face(Direction.SOUTH, f -> f.texture(WING).uvs(WING_U1, WING_V1, WING_U2, WING_V2))
            .face(Direction.NORTH, f -> f.texture(WING).uvs(WING_U2, WING_V1, WING_U1, WING_V2)))
        // Right wing (high x): mirrored.
        .element(e -> e.from(KEEL_X, WING_BOTTOM, KEEL_Z)
            .to(KEEL_X + 16, WING_TOP, KEEL_Z)
            .rotation(r -> r.origin(KEEL_X, WING_BOTTOM, KEEL_Z).singleAxis(Direction.Axis.Y, WING_DROOP))
            .face(Direction.SOUTH, f -> f.texture(WING).uvs(WING_U2, WING_V1, WING_U1, WING_V2))
            .face(Direction.NORTH, f -> f.texture(WING).uvs(WING_U1, WING_V1, WING_U2, WING_V2)))
        // Keel tube along the middle, on top of the wings.
        .element(e -> tube(e.from(KEEL_X - 0.5f, WING_BOTTOM, KEEL_Z).to(KEEL_X + 0.5f, WING_TOP - 1, KEEL_Z + 1)))
        // A-frame struts, from the keel down towards the player, spread apart.
        .element(e -> tube(e.from(KEEL_X - 0.5f, BAR_Y, KEEL_Z - STRUT_LENGTH)
            .to(KEEL_X + 0.5f, BAR_Y + 1, KEEL_Z)
            .rotation(r -> r.origin(KEEL_X, BAR_Y + 0.5f, KEEL_Z).singleAxis(Direction.Axis.Y, STRUT_ANGLE))))
        .element(e -> tube(e.from(KEEL_X - 0.5f, BAR_Y, KEEL_Z - STRUT_LENGTH)
            .to(KEEL_X + 0.5f, BAR_Y + 1, KEEL_Z)
            .rotation(r -> r.origin(KEEL_X, BAR_Y + 0.5f, KEEL_Z).singleAxis(Direction.Axis.Y, -STRUT_ANGLE))))
        // Control bar between the strut ends.
        .element(e -> tube(e.from(KEEL_X - 8, BAR_Y, -3).to(KEEL_X + 8, BAR_Y + 1, -2)))
        .build();

    private GliderModels3D() {
    }

    private static ElementBuilder tube(ElementBuilder element) {
        return element.allFaces((dir, face) -> face.texture(FRAME).uvs(FRAME_U1, FRAME_V1, FRAME_U2, FRAME_V2));
    }

    /** Writes the 3D model of every Ender IO glider item. */
    public static void createAll(BiConsumer<Identifier, ModelInstance> modelOutput) {
        BuiltInRegistries.ITEM.stream()
            .filter(item -> item instanceof HangGliderItem)
            .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(EnderIO.MOD_ID))
            .forEach(item -> create(item, EnderIO.rl("item/glider_wing"), modelOutput));
    }

    private static void create(Item glider, Identifier wingTexture, BiConsumer<Identifier, ModelInstance> modelOutput) {
        Material wing = new Material(wingTexture);
        TEMPLATE.create(GliderModels.modelId(glider), new TextureMapping().put(WING, wing).put(FRAME, wing).put(TextureSlot.PARTICLE, wing),
            modelOutput);
    }
}
