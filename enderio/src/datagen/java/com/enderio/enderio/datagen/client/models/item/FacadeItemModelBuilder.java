package com.enderio.enderio.datagen.client.models.item;

import com.enderio.enderio.EnderIO;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.generators.template.CustomLoaderBuilder;

import java.util.Objects;

/**
 * Writes {@code "loader": "enderio:facades_item"} with the wrapped facade model.
 * TODO(26.3): Facade items probably become a custom {@code ItemModel} in the client port; keep in sync with it.
 */
public class FacadeItemModelBuilder extends CustomLoaderBuilder {

    private Identifier model;

    public FacadeItemModelBuilder() {
        super(EnderIO.rl("facades_item"), false);
    }

    public FacadeItemModelBuilder model(String name) {
        this.model = EnderIO.rl("block/" + name);
        return this;
    }

    @Override
    protected CustomLoaderBuilder copyInternal() {
        var copy = new FacadeItemModelBuilder();
        copy.model = this.model;
        return copy;
    }

    @Override
    public JsonObject toJson(JsonObject json) {
        json = super.toJson(json);
        JsonObject model = new JsonObject();
        model.addProperty("parent", Objects.requireNonNull(this.model, "Facade model not set").toString());
        json.add("model", model);
        return json;
    }
}
