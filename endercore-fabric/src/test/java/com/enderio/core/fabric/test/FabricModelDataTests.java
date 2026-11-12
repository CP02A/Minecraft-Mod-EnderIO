package com.enderio.core.fabric.test;

import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelProperty;
import com.enderio.core.platform.fabric.client.FabricModelData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The bridge between {@link EnderModelData} and Fabric's block entity render data ({@code getRenderData()} /
 * {@code getBlockEntityRenderData(pos)}).
 */
public class FabricModelDataTests {
    private static final EnderModelProperty<String> NAME = new EnderModelProperty<>("name");

    @Test
    public void providerDataIsTheRenderData() {
        EnderModelData data = EnderModelData.of(NAME, "paint");
        Object renderData = FabricModelData.renderData(() -> data);
        assertSame(data, renderData);
        assertEquals("paint", FabricModelData.fromRenderData(renderData).get(NAME));
    }

    @Test
    public void emptyDataIsNoRenderData() {
        assertNull(FabricModelData.renderData(() -> EnderModelData.EMPTY));
        assertSame(EnderModelData.EMPTY, FabricModelData.fromRenderData(null));
    }

    @Test
    public void otherModsRenderDataIsIgnored() {
        assertSame(EnderModelData.EMPTY, FabricModelData.fromRenderData("another mod's render data"));
    }
}
