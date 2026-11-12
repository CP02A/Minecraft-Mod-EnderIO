package com.enderio.core.platform.fabric.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.math.Axis;
import com.mojang.math.Transformation;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * NeoForge's model root transform ({@code "transform"} in a block model) on Fabric: the JSON format of NeoForge's
 * {@code TransformationHelper.Deserializer} and the way {@code UnbakedElementsHelper#composeRootTransformIntoModelState}
 * prepends it to the model state.
 */
public final class NeoForgeTransforms {
    private static final Vector3fc OPPOSING_CORNER = new Vector3f(1, 1, 1);

    private NeoForgeTransforms() {
    }

    /** Removes {@code "transform"} from the model JSON and parses it; identity when absent. */
    static Transformation take(JsonObject model) {
        JsonElement transform = model.remove("transform");
        return transform == null ? Transformation.IDENTITY : parse(transform);
    }

    /** A model state with {@code transform} (in model coordinates, 0..1) applied before {@code state}. */
    public static ModelState compose(ModelState state, Transformation transform) {
        if (Transformation.IDENTITY.equals(transform)) {
            return state;
        }

        // As NeoForge: move the origin as if the negative corner were the block centre, matching how FaceBakery applies
        // the model state's transformation around the block centre.
        Transformation centred = applyOrigin(transform, new Vector3f(-.5F, -.5F, -.5F));
        Transformation composed = state.transformation().compose(centred);
        return new ModelState() {
            @Override
            public Transformation transformation() {
                return composed;
            }

            @Override
            public Matrix4fc faceTransformation(Direction side) {
                return state.faceTransformation(side);
            }

            @Override
            public Matrix4fc inverseFaceTransformation(Direction side) {
                return state.inverseFaceTransformation(side);
            }
        };
    }

    static Transformation applyOrigin(Transformation transform, Vector3fc origin) {
        if (Transformation.IDENTITY.equals(transform)) {
            return Transformation.IDENTITY;
        }

        return new Transformation(new Matrix4f().translation(origin.x(), origin.y(), origin.z())
            .mul(transform.getMatrix())
            .translate(-origin.x(), -origin.y(), -origin.z()));
    }

    static Transformation parse(JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            if (json.getAsString().equals("identity")) {
                return Transformation.IDENTITY;
            }
            throw new JsonParseException("TRSR: unknown default string: " + json.getAsString());
        }
        if (json.isJsonArray()) {
            return new Transformation(parseMatrix(json));
        }
        if (!json.isJsonObject()) {
            throw new JsonParseException("TRSR: expected array or object, got: " + json);
        }

        JsonObject obj = json.getAsJsonObject();
        if (obj.has("matrix")) {
            if (obj.size() > 1) {
                throw new JsonParseException("TRSR: can't combine matrix and other keys");
            }
            return new Transformation(parseMatrix(obj.get("matrix")));
        }

        Set<String> elements = new HashSet<>(obj.keySet());
        Vector3f translation = null;
        Quaternionf leftRotation = null;
        Vector3f scale = null;
        Quaternionf rightRotation = null;
        // NeoForge's default origin (kept there for compatibility).
        Vector3fc origin = OPPOSING_CORNER;
        if (obj.has("translation")) {
            translation = new Vector3f(floats(obj.get("translation"), 3, "Translation"));
            elements.remove("translation");
        }
        if (obj.has("rotation")) {
            leftRotation = parseRotation(obj.get("rotation"));
            elements.remove("rotation");
        } else if (obj.has("left_rotation")) {
            leftRotation = parseRotation(obj.get("left_rotation"));
            elements.remove("left_rotation");
        }
        if (obj.has("scale")) {
            JsonElement s = obj.get("scale");
            if (s.isJsonArray()) {
                scale = new Vector3f(floats(s, 3, "Scale"));
            } else {
                float value = s.getAsFloat();
                scale = new Vector3f(value, value, value);
            }
            elements.remove("scale");
        }
        if (obj.has("right_rotation")) {
            rightRotation = parseRotation(obj.get("right_rotation"));
            elements.remove("right_rotation");
        } else if (obj.has("post-rotation")) {
            rightRotation = parseRotation(obj.get("post-rotation"));
            elements.remove("post-rotation");
        }
        if (obj.has("origin")) {
            origin = parseOrigin(obj.get("origin"));
            elements.remove("origin");
        }
        if (!elements.isEmpty()) {
            throw new JsonParseException("TRSR: unknown keys " + elements);
        }

        return applyOrigin(new Transformation(translation, leftRotation, scale, rightRotation), origin);
    }

    private static Vector3fc parseOrigin(JsonElement origin) {
        if (origin.isJsonArray()) {
            return new Vector3f(floats(origin, 3, "Origin"));
        }
        return switch (origin.getAsString()) {
            case "center" -> new Vector3f(.5F, .5F, .5F);
            case "corner" -> new Vector3f();
            case "opposing-corner" -> OPPOSING_CORNER;
            default -> throw new JsonParseException("Origin: expected an array or one of 'center', 'corner', 'opposing-corner'");
        };
    }

    private static Quaternionf parseRotation(JsonElement e) {
        if (e.isJsonObject()) {
            return parseAxisRotation(e.getAsJsonObject());
        }
        if (!e.isJsonArray()) {
            throw new JsonParseException("Rotation: expected array or object, got: " + e);
        }

        JsonArray array = e.getAsJsonArray();
        if (!array.isEmpty() && array.get(0).isJsonObject()) {
            Quaternionf result = new Quaternionf();
            for (JsonElement axis : array) {
                result.mul(parseAxisRotation(axis.getAsJsonObject()));
            }
            return result;
        }
        if (array.size() == 3) {
            float[] xyz = floats(e, 3, "Rotation");
            float toRadians = (float) Math.PI / 180;
            return new Quaternionf().rotationXYZ(xyz[0] * toRadians, xyz[1] * toRadians, xyz[2] * toRadians);
        }
        float[] q = floats(e, 4, "Rotation");
        return new Quaternionf(q[0], q[1], q[2], q[3]);
    }

    private static Quaternionf parseAxisRotation(JsonObject obj) {
        if (obj.size() != 1) {
            throw new JsonParseException("Axis rotation: expected single axis object, got: " + obj);
        }
        Map.Entry<String, JsonElement> entry = obj.entrySet().iterator().next();
        float degrees = entry.getValue().getAsFloat();
        return switch (entry.getKey()) {
            case "x" -> Axis.XP.rotationDegrees(degrees);
            case "y" -> Axis.YP.rotationDegrees(degrees);
            case "z" -> Axis.ZP.rotationDegrees(degrees);
            default -> throw new JsonParseException("Axis rotation: expected single axis key, got: " + entry.getKey());
        };
    }

    private static Matrix4f parseMatrix(JsonElement e) {
        JsonArray rows = e.getAsJsonArray();
        if (rows.size() != 3) {
            throw new JsonParseException("Matrix: expected an array of length 3, got: " + rows.size());
        }
        Matrix4f matrix = new Matrix4f();
        for (int row = 0; row < 3; row++) {
            float[] values = floats(rows.get(row), 4, "Matrix row");
            for (int column = 0; column < 4; column++) {
                matrix.set(column, row, values[column]);
            }
        }
        matrix.determineProperties();
        return matrix;
    }

    private static float[] floats(JsonElement e, int length, String what) {
        if (!e.isJsonArray() || e.getAsJsonArray().size() != length) {
            throw new JsonParseException(what + ": expected an array of length " + length + ", got: " + e);
        }
        float[] result = new float[length];
        for (int i = 0; i < length; i++) {
            result[i] = e.getAsJsonArray().get(i).getAsFloat();
        }
        return result;
    }
}
