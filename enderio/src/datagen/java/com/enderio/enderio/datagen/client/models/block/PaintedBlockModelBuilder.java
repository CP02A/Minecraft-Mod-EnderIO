package com.enderio.enderio.datagen.client.models.block;

import com.enderio.enderio.EnderIO;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.CustomLoaderBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Writes {@code "loader": "enderio:painted_block"} with the reference block and item texture rotation.
 * TODO(26.3): Must match whatever the ported client registers for painted block models (owned by the client port).
 */
public class PaintedBlockModelBuilder extends CustomLoaderBuilder {

    @Nullable
    private Block referenceBlock = null;
    private Direction itemTextureRotation = Direction.NORTH;

    public PaintedBlockModelBuilder() {
        super(EnderIO.rl("painted_block"), false);
    }

    public PaintedBlockModelBuilder reference(Block referenceBlock) {
        this.referenceBlock = referenceBlock;
        return this;
    }

    public PaintedBlockModelBuilder itemTextureRotation(@Nullable Direction direction) {
        this.itemTextureRotation = direction == null ? Direction.NORTH : direction;
        return this;
    }

    @Override
    protected CustomLoaderBuilder copyInternal() {
        var copy = new PaintedBlockModelBuilder();
        copy.referenceBlock = this.referenceBlock;
        copy.itemTextureRotation = this.itemTextureRotation;
        return copy;
    }

    @Override
    public JsonObject toJson(JsonObject json) {
        json = super.toJson(json);
        json.addProperty("reference", BuiltInRegistries.BLOCK.getKey(
            Objects.requireNonNull(referenceBlock, "Reference block was null!")).toString());
        if (itemTextureRotation != Direction.NORTH) {
            json.addProperty("item_texture_rotation", itemTextureRotation.toString());
        }
        return json;
    }
}
