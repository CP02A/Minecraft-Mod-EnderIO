package com.enderio.core.fabric.gametest;

import com.enderio.core.common.fluid.FluidBehaviour;
import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import com.enderio.core.common.registries.BlockEntityTypeDeferredRegister;
import com.enderio.core.common.registries.FluidDeferredHolders;
import com.enderio.core.common.registries.FluidDeferredRegister;
import com.enderio.core.common.transfer.EnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.ItemStackHandler;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.platform.DataMapSpec;
import com.enderio.core.platform.EnderDataMap;
import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.EnderModelProperty;
import com.enderio.core.platform.Exposed;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.fabric.client.FabricModelData;
import com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack;
import com.enderio.core.shim.neoforged.neoforge.fluids.SimpleFluidContent;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredBlock;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredHolder;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredItem;
import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.base.SimpleEnergyStorage;

import java.util.List;
import java.util.stream.Stream;

/**
 * Test content for the Fabric game tests, registered through endercore's shared registration helpers and the shim
 * (so the tests also cover {@code DeferredRegister}, {@code BlockEntityTypeDeferredRegister} and the deferred platform
 * exposure registration):
 * <ul>
 *     <li>{@link #MACHINE}: a block entity with Ender IO handlers (2 item slots, 10 000 energy, a 4 000 mB tank),
 *     exposed with {@code exposeItems/exposeFluids/exposeEnergy}.</li>
 *     <li>{@link #TR_BUFFER}: a block entity exposing a plain Team Reborn Energy storage, for the reverse direction.</li>
 *     <li>{@link #MODEL_DATA}: a block entity providing {@code EnderModelData} ({@link #PAINT}: gold) to the
 *     level-aware block state model of the client game test.</li>
 *     <li>{@link #BATTERY}/{@link #CANISTER}: items with energy / a fluid tank in data components
 *     ({@code exposeItemEnergy}, {@code exposeItemFluids}).</li>
 *     <li>{@link #TEST_FLUID}: a fluid with block, bucket and a random-tick {@code FluidBehaviour}, registered through
 *     {@code FluidDeferredRegister} (phase 3c).</li>
 *     <li>{@link #TEST_VALUES}: a data map read from NeoForge-format JSON; {@link #SYNCED_REGISTRY} and
 *     {@link #LOCAL_REGISTRY}: custom registries.</li>
 *     <li>{@link #MIN_COUNT}: a custom ingredient type ({@code Services.INGREDIENTS}), used in NeoForge's JSON format by
 *     {@code data/endercore_gametest/recipe/min_count_ingredient.json}.</li>
 * </ul>
 */
public final class EnderCoreGameTestMod implements ModInitializer {
    public static final String MOD_ID = "endercore_gametest";

    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final BlockEntityTypeDeferredRegister BLOCK_ENTITIES = BlockEntityTypeDeferredRegister.create(MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY =
        COMPONENTS.registerComponentType("energy", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID =
        COMPONENTS.registerComponentType("fluid", builder -> builder.persistent(SimpleFluidContent.CODEC)
            .networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DeferredBlock<MachineBlock> MACHINE_BLOCK = BLOCKS.registerBlock("machine", MachineBlock::new);
    public static final DeferredBlock<TrBufferBlock> TR_BUFFER_BLOCK = BLOCKS.registerBlock("tr_buffer", TrBufferBlock::new);
    public static final DeferredBlock<ModelDataBlock> MODEL_DATA_BLOCK = BLOCKS.registerBlock("model_data_block",
        ModelDataBlock::new, properties -> properties.noOcclusion());

    public static final DeferredItem<Item> BATTERY = ITEMS.registerSimpleItem("battery", properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> CANISTER = ITEMS.registerSimpleItem("canister", properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> WATER_CANISTER = ITEMS.registerSimpleItem("water_canister", properties -> properties.stacksTo(1));

    public static final FluidDeferredRegister FLUIDS = FluidDeferredRegister.create(MOD_ID);

    public static final FluidDeferredHolders TEST_FLUID = FLUIDS.builder("test_fluid")
        .fluidProperties(p -> p.lightLevel(7).density(1200).viscosity(3000).temperature(500))
        .behaviour(new FluidBehaviour() {
            @Override
            public boolean isRandomlyTicking() {
                return true;
            }
        })
        .tintColor(0xFF40C0FF)
        .defaultBucket()
        .register();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE = BLOCK_ENTITIES
        .builder("machine", MachineBlockEntity::new, MACHINE_BLOCK::get)
        .exposeItems((be, side) -> Exposed.items(be.items))
        .exposeEnergy((be, side) -> Exposed.of(be.energy, be.energyState))
        .exposeFluids((be, side) -> Exposed.of(be.tank, be.tank))
        .build();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrBufferBlockEntity>> TR_BUFFER =
        BLOCK_ENTITIES.register("tr_buffer", TrBufferBlockEntity::new, TR_BUFFER_BLOCK::get);

    /** The block whose model {@link #MODEL_DATA_BLOCK} shows, passed as model data (client game test). */
    public static final EnderModelProperty<Block> PAINT = new EnderModelProperty<>("paint");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ModelDataBlockEntity>> MODEL_DATA =
        BLOCK_ENTITIES.register("model_data_block", ModelDataBlockEntity::new, MODEL_DATA_BLOCK::get);

    /**
     * Data map in NeoForge's format: {@code data/endercore_gametest/data_maps/item/test_values.json}.
     */
    public static final EnderDataMap<Item, Integer> TEST_VALUES = Services.DATA_MAPS.register(
        DataMapSpec.of(Identifier.fromNamespaceAndPath(MOD_ID, "test_values"), Registries.ITEM, Codec.INT)
            .synced(Codec.INT, false)
            .withRemover());

    /** Custom registries created through {@code Services.REGISTRIES}, filled through the shim DeferredRegister. */
    public static final ResourceKey<Registry<TestEntry>> SYNCED_REGISTRY_KEY =
        ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MOD_ID, "synced_entries"));
    public static final ResourceKey<Registry<TestEntry>> LOCAL_REGISTRY_KEY =
        ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MOD_ID, "local_entries"));
    public static final Registry<TestEntry> SYNCED_REGISTRY = Services.REGISTRIES.createRegistry(SYNCED_REGISTRY_KEY, true);
    public static final Registry<TestEntry> LOCAL_REGISTRY = Services.REGISTRIES.createRegistry(LOCAL_REGISTRY_KEY, false);
    private static final DeferredRegister<TestEntry> ENTRIES = DeferredRegister.create(SYNCED_REGISTRY_KEY, MOD_ID);
    public static final DeferredHolder<TestEntry, TestEntry> FIRST_ENTRY = ENTRIES.register("first", () -> new TestEntry(1));
    private static final DeferredRegister<TestEntry> LOCAL_ENTRIES = DeferredRegister.create(LOCAL_REGISTRY_KEY, MOD_ID);
    public static final DeferredHolder<TestEntry, TestEntry> LOCAL_ENTRY = LOCAL_ENTRIES.register("local", () -> new TestEntry(2));

    public record TestEntry(int value) {
    }

    /** A custom ingredient: an item with at least {@code count} items in the stack (not simple). */
    public record MinCountIngredient(Holder<Item> item, int count) implements EnderIngredient {
        public static final MapCodec<MinCountIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Item.CODEC.fieldOf("item").forGetter(MinCountIngredient::item),
                Codec.INT.fieldOf("count").forGetter(MinCountIngredient::count))
            .apply(instance, MinCountIngredient::new));

        @Override
        public boolean test(ItemStack stack) {
            return stack.is(item) && stack.getCount() >= count;
        }

        @Override
        public Stream<Holder<Item>> items() {
            return Stream.of(item);
        }

        @Override
        public boolean isSimple() {
            return false;
        }

        @Override
        public EnderIngredientType<?> type() {
            return MIN_COUNT;
        }
    }

    public static final EnderIngredientType<MinCountIngredient> MIN_COUNT = EnderIngredientType.of(
        Identifier.fromNamespaceAndPath(MOD_ID, "min_count"), MinCountIngredient.CODEC);

    static {
        Services.INGREDIENTS.register(MIN_COUNT);
        // Registered before the items exist: exercises the deferred registration on Fabric.
        Services.TRANSFER.exposeItemEnergy(ENERGY, stack -> 1000, List.of(BATTERY));
        Services.TRANSFER.exposeItemFluids(FLUID, stack -> 2000, List.of(CANISTER));
        Services.TRANSFER.exposeItemFluids(FLUID, stack -> 2000, fluid -> fluid.isSame(Fluids.WATER), List.of(WATER_CANISTER));
    }

    @Override
    public void onInitialize() {
        // Fabric replacement for register(IEventBus), in vanilla registry order.
        COMPONENTS.register();
        BLOCKS.register();
        ITEMS.register();
        BLOCK_ENTITIES.register();
        ENTRIES.register();
        LOCAL_ENTRIES.register();
        // Loader-neutral: the platform's own registers (none on Fabric), then fluids, blocks, items.
        FLUIDS.registers().forEach(DeferredRegister::register);
        team.reborn.energy.api.EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.storage, TR_BUFFER.get());
        // RecipeSyncGameTests: the data pack's min_count_ingredient recipe is shapeless.
        Services.EVENTS.onCommonSetup(() -> {
            net.minecraft.world.item.crafting.RecipeType<?> crafting = net.minecraft.world.item.crafting.RecipeType.CRAFTING;
            com.enderio.core.common.recipes.RecipeLookup.syncToClients(crafting);
            com.enderio.core.common.recipes.RecipeLookup.syncSerializersToClients(
                net.minecraft.world.item.crafting.ShapelessRecipe.SERIALIZER);
        });
    }

    public static final class MachineBlock extends Block implements EntityBlock {
        public MachineBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new MachineBlockEntity(pos, state);
        }
    }

    public static final class MachineBlockEntity extends BlockEntity {
        public final ItemStackHandler items = new ItemStackHandler(2);
        public final EnergyStorage energy = new EnergyStorage(10_000);
        public final StateSnapshotter<Integer> energyState = StateSnapshotter.of(energy);
        public final TestTank tank = new TestTank(4000);

        public MachineBlockEntity(BlockPos pos, BlockState state) {
            super(MACHINE.get(), pos, state);
        }
    }

    public static final class TrBufferBlock extends Block implements EntityBlock {
        public TrBufferBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new TrBufferBlockEntity(pos, state);
        }
    }

    public static final class TrBufferBlockEntity extends BlockEntity {
        public final SimpleEnergyStorage storage = new SimpleEnergyStorage(1000, 1000, 1000);

        public TrBufferBlockEntity(BlockPos pos, BlockState state) {
            super(TR_BUFFER.get(), pos, state);
        }
    }

    public static final class ModelDataBlock extends Block implements EntityBlock {
        public ModelDataBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ModelDataBlockEntity(pos, state);
        }
    }

    /**
     * Provides model data the way Ender IO's block entities do; {@code getRenderData()} is what Ender IO's Fabric
     * mixin adds to its provider classes ({@code FabricModelData}).
     */
    public static final class ModelDataBlockEntity extends BlockEntity implements EnderModelDataProvider {
        public ModelDataBlockEntity(BlockPos pos, BlockState state) {
            super(MODEL_DATA.get(), pos, state);
        }

        @Override
        public EnderModelData getEnderModelData() {
            return EnderModelData.of(PAINT, Blocks.GOLD_BLOCK);
        }

        @Override
        public @Nullable Object getRenderData() {
            return FabricModelData.renderData(this);
        }
    }

    /**
     * A single-tank Ender IO fluid handler that is its own state snapshotter.
     */
    public static final class TestTank implements IFluidHandler, StateSnapshotter<FluidStack> {
        private final int capacity;
        private FluidStack fluid = FluidStack.EMPTY;

        public TestTank(int capacity) {
            this.capacity = capacity;
        }

        public FluidStack fluid() {
            return fluid;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return fluid;
        }

        @Override
        public int getTankCapacity(int tank) {
            return capacity;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, resource)) {
                return 0;
            }

            int filled = Math.min(resource.getAmount(), capacity - fluid.getAmount());
            if (filled > 0 && action.execute()) {
                fluid = resource.copyWithAmount(fluid.getAmount() + filled);
            }

            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(fluid, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int drained = Math.min(maxDrain, fluid.getAmount());
            if (drained <= 0) {
                return FluidStack.EMPTY;
            }

            FluidStack result = fluid.copyWithAmount(drained);
            if (action.execute()) {
                fluid = fluid.getAmount() == drained ? FluidStack.EMPTY : fluid.copyWithAmount(fluid.getAmount() - drained);
            }

            return result;
        }

        @Override
        public FluidStack createSnapshot() {
            return fluid.copy();
        }

        @Override
        public void revertToSnapshot(FluidStack snapshot) {
            fluid = snapshot;
        }
    }
}
