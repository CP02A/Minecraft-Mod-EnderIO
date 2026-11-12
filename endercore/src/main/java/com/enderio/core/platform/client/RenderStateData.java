package com.enderio.core.platform.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * A typed extra value stored on entity render states, loader-neutral (NeoForge: {@code ContextKey} with
 * {@code setRenderData}/{@code getRenderData}; Fabric: {@code RenderStateDataKey} with {@code FabricRenderState}).
 * Created by {@link PlatformClient#renderStateData}.
 */
public interface RenderStateData<T> {
    @Nullable
    T get(EntityRenderState state);

    /**
     * Sets the value; null clears it.
     */
    void set(EntityRenderState state, @Nullable T value);
}
