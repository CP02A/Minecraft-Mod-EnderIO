package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelDataProvider;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * {@link EnderModelData} on Fabric: it travels as the block entity's render data ({@link RenderDataBlockEntity}),
 * which Fabric snapshots on the main thread for section rebuilds, as NeoForge's model data manager does.
 * <p>
 * Fabric calls {@code RenderDataBlockEntity#getRenderData()} on block entities, so each {@link EnderModelDataProvider}
 * class must return {@link #renderData} from it: Ender IO does this with a mixin into the topmost provider classes
 * (the Fabric counterpart of the NeoForge {@code ModelDataBlockEntityMixin}); a mod's own block entities can override
 * {@code getRenderData()} directly. (A mixin into {@code BlockEntity} itself would override Fabric API's injected
 * default for every block entity, which isolation rule 4 forbids.)
 */
public final class FabricModelData {
    private FabricModelData() {
    }

    /**
     * The value to return from {@code getRenderData()} of an {@link EnderModelDataProvider} block entity.
     */
    @Nullable
    public static Object renderData(EnderModelDataProvider provider) {
        EnderModelData data = provider.getEnderModelData();
        return data.isEmpty() ? null : data;
    }

    /**
     * {@code ClientServices.CLIENT.getModelData} on Fabric: the render data at {@code pos} ({@code FabricBlockGetter}), if it is model data.
     */
    public static EnderModelData get(BlockAndTintGetter level, BlockPos pos) {
        return fromRenderData(level.getBlockEntityRenderData(pos));
    }

    public static EnderModelData fromRenderData(@Nullable Object renderData) {
        return renderData instanceof EnderModelData data ? data : EnderModelData.EMPTY;
    }
}
