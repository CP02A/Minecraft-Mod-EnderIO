package com.enderio.enderio.platform.fabric.client.mixin;

import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.fabric.client.FabricModelData;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.enderio.enderio.foundation.block.entity.MachineBlockEntity;
import com.enderio.enderio.foundation.block.entity.legacy.LegacyMachineBlockEntity;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fabric counterpart of the NeoForge {@code ModelDataBlockEntityMixin}: Fabric API's
 * {@link RenderDataBlockEntity#getRenderData()} of Ender IO's {@link EnderModelDataProvider} block entities returns
 * their shared model data ({@link FabricModelData#renderData}), which Fabric snapshots for section rebuilds and
 * {@code ClientServices.CLIENT.getModelData} reads back. Targets the topmost class of each provider hierarchy (keep
 * the list in sync with the NeoForge mixin; {@code EnderIOClientMixinTests} checks every provider). Only Ender IO's
 * own classes change: the method overrides Fabric API's injected default with its exact signature (rule 4).
 * Client only (only the client renderer reads render data).
 */
@Mixin({ SinglePaintedBlockEntity.class, MachineBlockEntity.class, LegacyMachineBlockEntity.class,
    CapacitorBankBlockEntity.class, ConduitBundleBlockEntity.class })
public abstract class ModelDataBlockEntityMixin implements RenderDataBlockEntity {

    @Override
    @Nullable
    public Object getRenderData() {
        return FabricModelData.renderData((EnderModelDataProvider) this);
    }
}
