package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelDataProvider;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

/**
 * Carries {@link EnderModelData} in NeoForge's {@link ModelData} under one property, so it travels through NeoForge's
 * model data manager (and its thread-safe snapshots for section rebuilds) unchanged.
 */
public final class NeoForgeModelData {
    public static final ModelProperty<EnderModelData> PROPERTY = new ModelProperty<>();

    private NeoForgeModelData() {
    }

    /**
     * For {@code IBlockEntityExtension#getModelData} of an {@link EnderModelDataProvider}.
     *
     * @return {@link ModelData#EMPTY} for empty data, as the block entities returned before.
     */
    public static ModelData wrap(EnderModelData data) {
        return data.isEmpty() ? ModelData.EMPTY : ModelData.of(PROPERTY, data);
    }

    public static EnderModelData unwrap(ModelData data) {
        EnderModelData result = data.get(PROPERTY);
        return result == null ? EnderModelData.EMPTY : result;
    }
}
