package com.enderio.core.common.registries;

import com.enderio.core.common.fluid.FluidDefinition;
import com.enderio.core.platform.PlatformFluids;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

public final class FluidDeferredHolders {
    private FluidDefinition definition;
    private PlatformFluids.Registrar platform;
    private DeferredHolder<Fluid, ? extends Fluid> source;
    private DeferredHolder<Fluid, ? extends FlowingFluid> flowing;
    private DeferredBlock<LiquidBlock> block;
    private @Nullable DeferredItem<BucketItem> bucket;

    /**
     * @return what the fluid was registered with (id, properties, behaviour).
     */
    public FluidDefinition definition() {
        return definition;
    }

    /**
     * @return the translation key of the fluid's name (NeoForge: the fluid type's description id).
     */
    public String descriptionId() {
        return definition.descriptionId();
    }

    /**
     * @deprecated NeoForge-only. Use {@link #definition()} or {@link #descriptionId()}.
     * @throws UnsupportedOperationException on loaders without fluid types
     */
    @Deprecated
    @SuppressWarnings({ "unchecked", "deprecation" })
    public DeferredHolder<FluidType, ? extends FluidType> type() {
        Object type = platform.nativeFluidType(definition);
        if (type == null) {
            throw new UnsupportedOperationException("This loader has no fluid types");
        }

        return (DeferredHolder<FluidType, ? extends FluidType>) type;
    }

    public DeferredHolder<Fluid, ? extends Fluid> source() {
        return source;
    }

    public DeferredHolder<Fluid, ? extends FlowingFluid> flowing() {
        return flowing;
    }

    public DeferredBlock<LiquidBlock> block() {
        return block;
    }

    public @Nullable DeferredItem<BucketItem> bucket() {
        return bucket;
    }

    void definition(FluidDefinition definition, PlatformFluids.Registrar platform) {
        this.definition = definition;
        this.platform = platform;
    }

    void source(DeferredHolder<Fluid, ? extends Fluid> source) {
        this.source = source;
    }

    void flowing(DeferredHolder<Fluid, ? extends FlowingFluid> flowing) {
        this.flowing = flowing;
    }

    void block(DeferredBlock<LiquidBlock> block) {
        this.block = block;
    }

    void bucket(@Nullable DeferredItem<BucketItem> bucket) {
        this.bucket = bucket;
    }
}
