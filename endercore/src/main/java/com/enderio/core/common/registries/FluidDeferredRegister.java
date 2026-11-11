package com.enderio.core.common.registries;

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
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.UnaryOperator;

public class FluidDeferredRegister {
    private final String namespace;
    private final DeferredRegister<FluidType> fluidTypes;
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
        fluidTypes = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, namespace);
        fluids = DeferredRegister.create(Registries.FLUID, namespace);
        blocks = DeferredRegister.createBlocks(namespace);
        items = DeferredRegister.createItems(namespace);
    }

    public Builder builder(String name) {
        return new Builder(name);
    }

    public DeferredRegister<FluidType> fluidTypesRegister() {
        return fluidTypes;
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

    public void register(IEventBus bus) {
        registers().forEach(register -> register.register(bus));
    }

    /**
     * @return the underlying deferred registers in registration order (fluid types, fluids, blocks, items), for
     *         loader-neutral registration.
     */
    public List<DeferredRegister<?>> registers() {
        return List.of(fluidTypes, fluids, blocks, items);
    }

    public class Builder {
        private final String name;

        private Function<FluidType.Properties, FluidType> fluidTypeFactory;
        private Function<BaseFlowingFluid.Properties, BaseFlowingFluid> sourceFluidFactory;
        private Function<BaseFlowingFluid.Properties, BaseFlowingFluid> flowingFluidFactory;
        private FluidType.Properties fluidTypeProperties;
        private BiFunction<FlowingFluid, BlockBehaviour.Properties, ? extends LiquidBlock> blockFactory;
        private BlockBehaviour.Properties blockProperties;

        @Nullable
        private BiFunction<Fluid, Item.Properties, ? extends BucketItem> bucketFactory;

        private int tintColor = 0xFFFFFFFF;

        private Builder(String name) {
            this.name = name;

            fluidTypeProperties = FluidType.Properties.create();

            // Fluid textures and tint are registered client-side as fluid models, see renderInfo().
            fluidTypeFactory = FluidType::new;

            sourceFluidFactory = BaseFlowingFluid.Source::new;
            flowingFluidFactory = BaseFlowingFluid.Flowing::new;

            blockFactory = LiquidBlock::new;
            blockProperties = BlockBehaviour.Properties.ofFullCopy(Blocks.WATER);
        }

        public Builder fluidTypeFactory(Function<FluidType.Properties, FluidType> fluidTypeFactory) {
            this.fluidTypeFactory = fluidTypeFactory;
            return this;
        }

        public Builder customFluid(
            Function<BaseFlowingFluid.Properties, BaseFlowingFluid> sourceFluidFactory,
            Function<BaseFlowingFluid.Properties, BaseFlowingFluid> flowingFluidFactory) {
            this.sourceFluidFactory = sourceFluidFactory;
            this.flowingFluidFactory = flowingFluidFactory;
            return this;
        }

        public Builder fluidProperties(UnaryOperator<FluidType.Properties> fluidProperties) {
            this.fluidTypeProperties = fluidProperties.apply(this.fluidTypeProperties);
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

            // Register everything.
            fluid.type(fluidTypes.register(name, () -> fluidTypeFactory.apply(fluidTypeProperties)));
            fluid.source(fluids.register("fluid_" + name + "_still", () -> sourceFluidFactory.apply(fluid.createProperties())));
            fluid.flowing(fluids.register("fluid_" + name + "_flowing", () -> flowingFluidFactory.apply(fluid.createProperties())));
            fluid.block(blocks.registerBlock(name, properties -> blockFactory.apply(fluid.flowing().get(), properties), () -> blockProperties));

            if (bucketFactory != null) {
                var factory = bucketFactory;
                fluid.bucket(items.registerItem(name + "_bucket", properties -> factory.apply(fluid.source().get(), properties)));
            }

            renderInfo.add(new FluidRenderInfo(fluid.source(), fluid.flowing(),
                Identifier.fromNamespaceAndPath(namespace, "block/" + name + "_still"),
                Identifier.fromNamespaceAndPath(namespace, "block/" + name + "_flowing"),
                tintColor));

            return fluid;
        }
    }
}
