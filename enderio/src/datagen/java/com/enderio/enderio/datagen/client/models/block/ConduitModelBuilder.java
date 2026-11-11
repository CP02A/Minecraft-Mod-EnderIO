package com.enderio.enderio.datagen.client.models.block;

import com.enderio.enderio.EnderIO;
import net.neoforged.neoforge.client.model.generators.template.CustomLoaderBuilder;

/**
 * Writes {@code "loader": "enderio:conduit"} for the conduit bundle block model.
 * TODO(26.3): Must match whatever the ported client registers for the conduit bundle model (owned by the client port).
 */
public class ConduitModelBuilder extends CustomLoaderBuilder {
    public ConduitModelBuilder() {
        super(EnderIO.rl("conduit"), false);
    }

    @Override
    protected CustomLoaderBuilder copyInternal() {
        return new ConduitModelBuilder();
    }
}
