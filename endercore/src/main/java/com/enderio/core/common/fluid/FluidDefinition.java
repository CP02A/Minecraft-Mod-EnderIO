package com.enderio.core.common.fluid;

import com.enderio.core.common.registries.FluidDeferredHolders;
import net.minecraft.util.Util;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Everything a platform needs to create one fluid of a
 * {@link com.enderio.core.common.registries.FluidDeferredRegister FluidDeferredRegister}.
 *
 * @param id         the fluid's name; the fluids themselves are {@code <ns>:fluid_<name>_still/_flowing}
 * @param properties a private copy of the builder's properties
 * @param behaviour  extra behaviour, or null
 * @param holders    the source, flowing, block and bucket holders (resolve only after registration)
 */
public record FluidDefinition(Identifier id, FluidProperties properties, @Nullable FluidBehaviour behaviour,
    FluidDeferredHolders holders) {

    /**
     * The translation key of the fluid name: {@link FluidProperties#descriptionId()} or, as NeoForge's
     * {@code FluidType} does, {@code fluid_type.<namespace>.<name>}.
     */
    public String descriptionId() {
        String descriptionId = properties.descriptionId();
        return descriptionId != null ? descriptionId : Util.makeDescriptionId("fluid_type", id);
    }
}
