package com.enderio.core.common.registries;

import com.enderio.core.common.fluid.FluidBehaviour;
import com.enderio.core.common.fluid.FluidDefinition;
import com.enderio.core.common.fluid.FluidProperties;
import com.enderio.core.platform.PlatformFluids;
import com.enderio.core.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Registers fluids together with their liquid block and bucket. Loader-neutral: the fluids themselves and any
 * loader-specific attributes come from {@link Services#FLUIDS}.
 */
public class FluidDeferredRegister {
    private final String namespace;
    private final PlatformFluids.Registrar platform;
    private final DeferredRegister<Fluid> fluids;
    private final DeferredRegister.Blocks blocks;
    private final DeferredRegister.Items items;
    private final List<FluidRenderInfo> renderInfo = new ArrayList<>();

    /**
     * Client rendering details for a registered fluid. Consumed by the client to register fluid models.
     */
    public record FluidRenderInfo(Supplier<? extends Fluid> source, Supplier<? extends Fluid> flowing,
                                  Identifier stillTexture, Identifier flowingTexture, int tintColor) {
    }

    public static FluidDeferredRegister create(String namespace) {
        return new FluidDeferredRegister(namespace);
    }

    protected FluidDeferredRegister(String namespace) {
        this.namespace = namespace;
        platform = Services.FLUIDS.createRegistrar(namespace);
        fluids = DeferredRegister.create(Registries.FLUID, namespace);
        blocks = DeferredRegister.createBlocks(namespace);
        items = DeferredRegister.createItems(namespace);
    }

    public Builder builder(String name) {
        return new Builder(name);
    }

    public DeferredRegister<Fluid> fluidsRegister() {
        return fluids;
    }

    public DeferredRegister.Items itemsRegister() {
        return items;
    }

    public DeferredRegister.Blocks blocksRegister() {
        return blocks;
    }

    /**
     * @return rendering details for every fluid registered through this register.
     */
    public List<FluidRenderInfo> renderInfo() {
        return List.copyOf(renderInfo);
    }

    /**
     * @return the underlying deferred registers in registration order (the platform's own, i.e. NeoForge's fluid
     *         types, then fluids, blocks, items), for loader-neutral registration.
     */
    public List<DeferredRegister<?>> registers() {
        List<DeferredRegister<?>> registers = new ArrayList<>(platform.registers());
        registers.add(fluids);
        registers.add(blocks);
        registers.add(items);
        return List.copyOf(registers);
    }

    /**
     * @deprecated NeoForge-only. Register each of {@link #registers()} with the loader instead.
     */
    @Deprecated
    public void register(IEventBus bus) {
        registers().forEach(register -> register.register(bus));
    }

    public class Builder {
        private final String name;

        private FluidProperties properties = new FluidProperties();
        private @Nullable FluidBehaviour behaviour;
        private @Nullable Function<BaseFlowingFluid.Properties, BaseFlowingFluid> legacySourceFactory;
        private @Nullable Function<BaseFlowingFluid.Properties, BaseFlowingFluid> legacyFlowingFactory;
        private BiFunction<FlowingFluid, BlockBehaviour.Properties, ? extends LiquidBlock> blockFactory;
        private BlockBehaviour.Properties blockProperties;

        @Nullable
        private BiFunction<Fluid, Item.Properties, ? extends BucketItem> bucketFactory;

        private int tintColor = 0xFFFFFFFF;

        private Builder(String name) {
            this.name = name;

            // Fluid textures and tint are registered client-side as fluid models, see renderInfo().
            blockFactory = LiquidBlock::new;
            blockProperties = BlockBehaviour.Properties.ofFullCopy(Blocks.WATER);
        }

        /**
         * Adds behaviour (random ticks, display ticks) to the platform's source and flowing fluids.
         */
        public Builder behaviour(FluidBehaviour behaviour) {
            this.behaviour = behaviour;
            return this;
        }

        /**
         * @deprecated NeoForge-only. Use {@link #behaviour(FluidBehaviour)}; this throws on other loaders.
         */
        @Deprecated
        public Builder customFluid(
            Function<BaseFlowingFluid.Properties, BaseFlowingFluid> sourceFluidFactory,
            Function<BaseFlowingFluid.Properties, BaseFlowingFluid> flowingFluidFactory) {
            this.legacySourceFactory = sourceFluidFactory;
            this.legacyFlowingFactory = flowingFluidFactory;
            return this;
        }

        public Builder fluidProperties(UnaryOperator<FluidProperties> fluidProperties) {
            this.properties = fluidProperties.apply(this.properties);
            return this;
        }

        public Builder defaultBucket() {
            this.bucketFactory = (fluid, properties) -> new BucketItem(fluid, properties
                .craftRemainder(Items.BUCKET)
                .stacksTo(1));
            return this;
        }

        public Builder bucketFactory(BiFunction<Fluid, Item.Properties, ? extends BucketItem> bucketFactory) {
            this.bucketFactory = bucketFactory;
            return this;
        }

        public Builder noBucket() {
            this.bucketFactory = null;
            return this;
        }

        public Builder blockProperties(UnaryOperator<BlockBehaviour.Properties> blockProperties) {
            this.blockProperties = blockProperties.apply(this.blockProperties);
            return this;
        }

        public Builder tintColor(int tintColor) {
            this.tintColor = tintColor;
            return this;
        }

        public FluidDeferredHolders register() {
            // Create the holder instance now so that we can reference it in the factories below.
            var fluid = new FluidDeferredHolders();
            var definition = new FluidDefinition(Identifier.fromNamespaceAndPath(namespace, name), properties.copy(),
                behaviour, fluid);
            fluid.definition(definition, platform);

            // Register everything.
            var sourceFactory = legacySourceFactory;
            var flowingFactory = legacyFlowingFactory;
            fluid.source(fluids.register("fluid_" + name + "_still", () -> sourceFactory != null
                ? sourceFactory.apply(legacyProperties(definition))
                : platform.createSource(definition)));
            fluid.flowing(fluids.register("fluid_" + name + "_flowing", () -> flowingFactory != null
                ? flowingFactory.apply(legacyProperties(definition))
                : platform.createFlowing(definition)));
            fluid.block(blocks.registerBlock(name, properties -> blockFactory.apply(fluid.flowing().get(), properties), () -> blockProperties));

            if (bucketFactory != null) {
                var factory = bucketFactory;
                fluid.bucket(items.registerItem(name + "_bucket", properties -> factory.apply(fluid.source().get(), properties)));
            }

            // The holders exist now; the objects are created when the registers are registered.
            platform.add(definition);

            renderInfo.add(new FluidRenderInfo(fluid.source(), fluid.flowing(),
                Identifier.fromNamespaceAndPath(namespace, "block/" + name + "_still"),
                Identifier.fromNamespaceAndPath(namespace, "block/" + name + "_flowing"),
                tintColor));

            return fluid;
        }

        @SuppressWarnings("deprecation")
        private BaseFlowingFluid.Properties legacyProperties(FluidDefinition definition) {
            return (BaseFlowingFluid.Properties) platform.nativeFluidProperties(definition);
        }
    }
}
