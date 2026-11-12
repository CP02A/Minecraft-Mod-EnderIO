package com.enderio.enderio.client.content.conduits.model.bundle;

import com.enderio.core.platform.EnderModelProperty;
import com.enderio.enderio.api.conduits.bundle.ConduitBundle;

/**
 * enderio-fabric stand-in for the conduit bundle render state (client packages excluded until the Fabric client
 * phase). {@code ConduitBundleBlockEntity#getEnderModelData} only runs for rendering; on Fabric it returns an empty
 * state for now. Same property id as the shared class.
 */
public final class ConduitBundleRenderState {
    public static final EnderModelProperty<ConduitBundleRenderState> PROPERTY =
        new EnderModelProperty<>("conduit_bundle_render_state");

    private ConduitBundleRenderState() {
    }

    public static ConduitBundleRenderState of(ConduitBundle bundle) {
        return new ConduitBundleRenderState();
    }
}
