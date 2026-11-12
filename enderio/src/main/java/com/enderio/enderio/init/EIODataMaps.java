package com.enderio.enderio.init;

import com.enderio.core.platform.EnderDataMap;
import com.enderio.enderio.api.components.GrindingBallData;
import com.enderio.enderio.foundation.datamap.RangeExtender;
import com.enderio.enderio.foundation.datamap.VatReagent;

import java.util.List;

/**
 * Ender IO's data maps. They are registered with {@code Services.DATA_MAPS} when their holder classes initialise;
 * {@link #register()} makes sure that happens during mod construction, in the order they used to be registered.
 */
public final class EIODataMaps {
    private EIODataMaps() {
    }

    public static List<EnderDataMap<?, ?>> register() {
        return List.of(VatReagent.DATA_MAP, RangeExtender.DATA_MAP, GrindingBallData.DATA_MAP_TYPE);
    }
}
