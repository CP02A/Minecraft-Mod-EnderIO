package com.enderio.core.platform.fabric.legacy;

import com.enderio.core.shim.neoforged.neoforge.capabilities.BlockCapability;
import com.enderio.core.shim.neoforged.neoforge.capabilities.ICapabilityProvider;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Fabric <b>compile stub</b> for {@code com.enderio.core.platform.neoforge.NeoForgeCapabilityBridge}, which the
 * deprecated {@code BlockEntityTypeDeferredRegister.Builder#capability} calls. A {@link BlockCapability} cannot exist
 * on Fabric, so this is never reached. Delete together with the bridge ({@code ShimAllowList.FABRIC_LEGACY_STUBS}).
 */
@Deprecated
public final class NeoForgeCapabilityBridge {
    private NeoForgeCapabilityBridge() {
    }

    public static <BE extends BlockEntity, T, C> void registerBlockEntity(
        DeferredHolder<BlockEntityType<?>, BlockEntityType<BE>> holder, BlockCapability<T, C> capability,
        ICapabilityProvider<? super BE, C, T> provider) {
        throw new UnsupportedOperationException("NeoForge capabilities do not exist on Fabric; use "
            + "BlockEntityTypeDeferredRegister.Builder#exposeItems/exposeFluids/exposeEnergy/lookup");
    }
}
