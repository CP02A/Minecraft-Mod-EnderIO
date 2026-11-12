package com.enderio.enderio.platform.neoforge.mixin;

import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.neoforge.NeoForgeModelData;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.enderio.enderio.foundation.block.entity.MachineBlockEntity;
import com.enderio.enderio.foundation.block.entity.legacy.LegacyMachineBlockEntity;
import net.neoforged.neoforge.common.extensions.IBlockEntityExtension;
import net.neoforged.neoforge.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;

/**
 * NeoForge's {@link IBlockEntityExtension#getModelData()} for Ender IO's {@link EnderModelDataProvider} block
 * entities (which used to override it directly): the shared {@code getEnderModelData()} wrapped by
 * {@link NeoForgeModelData}. Targets the topmost class of each provider hierarchy (subclasses such as
 * {@code DoublePaintedBlockEntity} and {@code PaintedTravelAnchorBlockEntity} override {@code getEnderModelData()}).
 * Keep the target list in sync with the classes implementing {@link EnderModelDataProvider};
 * {@code ModelDataBlockEntityMixinTests} checks it.
 */
@Mixin({ SinglePaintedBlockEntity.class, MachineBlockEntity.class, LegacyMachineBlockEntity.class,
    CapacitorBankBlockEntity.class, ConduitBundleBlockEntity.class })
public abstract class ModelDataBlockEntityMixin implements IBlockEntityExtension {

    @Override
    public ModelData getModelData() {
        return NeoForgeModelData.wrap(((EnderModelDataProvider) this).getEnderModelData());
    }
}
