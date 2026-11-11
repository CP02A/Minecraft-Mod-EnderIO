package com.enderio.enderio.datagen.client.models;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.content.machines.solar_panel.SolarPanelBlock;
import com.enderio.enderio.content.machines.solar_panel.SolarPanelTier;
import com.enderio.enderio.content.paint.block.PaintedStairBlock;
import com.enderio.enderio.datagen.client.models.block.ConduitModelBuilder;
import com.enderio.enderio.datagen.client.models.block.PaintedBlockModelBuilder;
import com.enderio.enderio.datagen.client.models.item.FacadeItemModelBuilder;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.properties.select.ComponentContents;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.loaders.CompositeModelBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import net.neoforged.neoforge.client.model.item.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static net.minecraft.client.data.models.BlockModelGenerators.NOP;
import static net.minecraft.client.data.models.BlockModelGenerators.ROTATION_HORIZONTAL_FACING;
import static net.minecraft.client.data.models.BlockModelGenerators.X_ROT_180;
import static net.minecraft.client.data.models.BlockModelGenerators.X_ROT_90;
import static net.minecraft.client.data.models.BlockModelGenerators.Y_ROT_180;
import static net.minecraft.client.data.models.BlockModelGenerators.Y_ROT_270;
import static net.minecraft.client.data.models.BlockModelGenerators.Y_ROT_90;
import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;

/**
 * Block states, block/item models and client item definitions (26.x {@code assets/<ns>/items/*.json}).
 * <p>
 * Replaces the NeoForge {@code BlockStateProvider} / {@code ItemModelProvider} pair, which no longer exist.
 * Render types are no longer part of model JSON in 26.x, so the old {@code renderType(...)} calls are gone.
 * <p>
 * Coordination with the client port: the custom loaders written here ({@code enderio:painted_block},
 * {@code enderio:conduit}, {@code enderio:facades_item}) and the item models that used to rely on BEWLRs (fluid tanks,
 * enderman head) must match whatever the client port registers. See the "Datagen" section of
 * {@code porting/PORT_STATUS.md}.
 */
public class EIOModelProvider extends ModelProvider {

    private static final TextureSlot PANEL = TextureSlot.create("panel");

    // Blocks whose block state files are hand-written in src/main/resources.
    private static final Set<String> HAND_WRITTEN_BLOCKSTATES = Set.of("cold_fire", "block_detector");

    private BlockModelGenerators blockModels;
    private ItemModelGenerators itemModels;

    public EIOModelProvider(PackOutput output) {
        super(output, EnderIO.MOD_ID);
    }

    @Override
    protected Stream<? extends Holder<Block>> getKnownBlocks() {
        return super.getKnownBlocks().filter(h -> !HAND_WRITTEN_BLOCKSTATES.contains(h.unwrapKey().orElseThrow().identifier().getPath()));
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        this.blockModels = blockModels;
        this.itemModels = itemModels;

        registerBlocks();
        registerMachineBlocks();
        registerFluids();
        registerItems();
    }

    // region Blocks

    private void registerBlocks() {
        // Alloys
        blockModels.createTrivialCube(EIOBlocks.CONDUCTIVE_ALLOY_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.ENERGETIC_ALLOY_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.VIBRANT_ALLOY_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.REDSTONE_ALLOY_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.PULSATING_ALLOY_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.DARK_STEEL_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.SOULARIUM_BLOCK.get());
        blockModels.createTrivialCube(EIOBlocks.END_STEEL_BLOCK.get());

        // Chassis (were translucent render type; 26.x derives the layer from the texture)
        blockModels.createTrivialCube(EIOBlocks.VOID_CHASSIS.get());
        blockModels.createTrivialCube(EIOBlocks.ENSOULED_CHASSIS.get());

        // Dark Steel Building Blocks
        ladderBlock(EIOBlocks.DARK_STEEL_LADDER.get());
        blockModels.createBarsAndItem(EIOBlocks.DARK_STEEL_BARS.get());
        blockModels.createDoor(EIOBlocks.DARK_STEEL_DOOR.get());
        blockModels.createOrientableTrapdoor(EIOBlocks.DARK_STEEL_TRAPDOOR.get());
        blockModels.createBarsAndItem(EIOBlocks.END_STEEL_BARS.get());
        blockModels.createTrivialCube(EIOBlocks.REINFORCED_OBSIDIAN.get());

        // Painted Blocks
        for (var pair : EIOBlocks.PAINTED_BLOCKS) {
            Block block = pair.left().get();
            paintedBlock(block, pair.right(), block instanceof PaintedStairBlock ? Direction.WEST : Direction.NORTH);
        }

        // Resetting Levers
        for (var lever : EIOBlocks.RESETTING_LEVERS) {
            resettingLever(lever.get());
        }

        // Glass Blocks
        Identifier fusedQuartzModel = EnderIO.rl("block/fused_quartz");
        Identifier clearGlassModel = EnderIO.rl("block/clear_glass");
        for (var glassBlocks : EIOBlocks.GLASS_BLOCKS.values()) {
            for (var block : glassBlocks.getAllBlocks().toList()) {
                Identifier model = block.get().glassIdentifier().explosionResistance() ? fusedQuartzModel : clearGlassModel;
                existingModelBlock(block.get(), model);
                blockModels.registerSimpleItemModel(block.get(), model);
            }
        }

        // Miscellaneous
        Identifier conduitModel = ExtendedModelTemplateBuilder.builder()
            .customLoader(ConduitModelBuilder::new, loader -> {})
            .build()
            .create(EIOBlocks.CONDUIT_BUNDLE.get(), new TextureMapping(), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(EIOBlocks.CONDUIT_BUNDLE.get(), plainVariant(conduitModel)));

        MultiVariant chain = plainVariant(TexturedModel.CHAIN.create(EIOBlocks.SOUL_CHAIN.get(), blockModels.modelOutput));
        blockModels.createAxisAlignedPillarBlockCustomModel(EIOBlocks.SOUL_CHAIN.get(), chain);
        blockModels.registerSimpleFlatItemModel(EIOBlocks.SOUL_CHAIN.asItem());

        // Models used by the hand-written cold fire block state.
        for (String name : new String[] { "fire_floor0", "fire_floor1", "fire_side0", "fire_side1", "fire_side_alt0", "fire_side_alt1",
            "fire_up0", "fire_up1", "fire_up_alt0", "fire_up_alt1" }) {
            new ModelTemplate(Optional.of(Identifier.withDefaultNamespace("block/" + name)), Optional.empty())
                .create(EnderIO.rl("block/" + name), new TextureMapping(), blockModels.modelOutput);
        }

        // TODO(26.3): Skull items render through SkullSpecialRenderer now. Ender IO's enderman skull type needs a client-side
        //  special model registration before this can use ItemModelUtils.specialModel(...); until then the item uses the
        //  (element-less) skull template.
        existingModelBlock(EIOBlocks.ENDERMAN_HEAD.get(), Identifier.withDefaultNamespace("block/skull"));
        existingModelBlock(EIOBlocks.WALL_ENDERMAN_HEAD.get(), Identifier.withDefaultNamespace("block/skull"));
        blockModels.registerSimpleItemModel(EIOBlocks.ENDERMAN_HEAD.get(), Identifier.withDefaultNamespace("item/template_skull"));

        blockModels.createTrivialCube(EIOBlocks.INDUSTRIAL_INSULATION.get());

        // Pressure Plates
        pressurePlate(EIOBlocks.DARK_STEEL_PRESSURE_PLATE.get());
        pressurePlate(EIOBlocks.SILENT_DARK_STEEL_PRESSURE_PLATE.get());
        pressurePlate(EIOBlocks.SOULARIUM_PRESSURE_PLATE.get());
        pressurePlate(EIOBlocks.SILENT_SOULARIUM_PRESSURE_PLATE.get());

        // Silent variants wrapping vanilla blocks
        silentPressurePlate(EIOBlocks.SILENT_OAK_PRESSURE_PLATE.get(), Blocks.OAK_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_ACACIA_PRESSURE_PLATE.get(), Blocks.ACACIA_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_DARK_OAK_PRESSURE_PLATE.get(), Blocks.DARK_OAK_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_SPRUCE_PRESSURE_PLATE.get(), Blocks.SPRUCE_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_BIRCH_PRESSURE_PLATE.get(), Blocks.BIRCH_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_JUNGLE_PRESSURE_PLATE.get(), Blocks.JUNGLE_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_CRIMSON_PRESSURE_PLATE.get(), Blocks.CRIMSON_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_WARPED_PRESSURE_PLATE.get(), Blocks.WARPED_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_STONE_PRESSURE_PLATE.get(), Blocks.STONE_PRESSURE_PLATE);
        silentPressurePlate(EIOBlocks.SILENT_POLISHED_BLACKSTONE_PRESSURE_PLATE.get(), Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE);
        silentWeightedPressurePlate(EIOBlocks.SILENT_HEAVY_WEIGHTED_PRESSURE_PLATE.get(), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE);
        silentWeightedPressurePlate(EIOBlocks.SILENT_LIGHT_WEIGHTED_PRESSURE_PLATE.get(), Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
    }

    private void registerMachineBlocks() {
        // Fluid Tanks
        fluidTank(EIOBlocks.FLUID_TANK.get(), false);
        fluidTank(EIOBlocks.PRESSURIZED_FLUID_TANK.get(), true);

        // Enchanter
        machineBlock(EIOBlocks.ENCHANTER.get(), false);

        // Enderface
        Identifier enderface = ModelTemplates.CUBE_ALL.create(EIOBlocks.ENDERFACE.get(),
            TextureMapping.cube(new Material(EnderIO.rl("block/enderface"))), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(EIOBlocks.ENDERFACE.get(), plainVariant(enderface)));

        // Progress Machines
        machineBlock(EIOBlocks.ALLOY_SMELTER.get(), true);
        machineBlock(EIOBlocks.PAINTING_MACHINE.get(), true);
        machineBlock(EIOBlocks.WIRELESS_CHARGER.get(), true);
        machineBlock(EIOBlocks.STIRLING_GENERATOR.get(), true);
        machineBlock(EIOBlocks.SAG_MILL.get(), true);
        machineBlock(EIOBlocks.SLICE_AND_SPLICE.get(), true);
        machineBlock(EIOBlocks.IMPULSE_HOPPER.get(), true);
        machineBlock(EIOBlocks.SOUL_BINDER.get(), true);
        machineBlock(EIOBlocks.CRAFTER.get(), true);
        machineBlock(EIOBlocks.DRAIN.get(), true);
        machineBlock(EIOBlocks.POWERED_SPAWNER.get(), true);
        machineBlock(EIOBlocks.SOUL_ENGINE.get(), true);

        // Machines
        machineBlock(EIOBlocks.WIRED_CHARGER.get(), false);

        // Blocks with hand-written models
        existingModelBlock(EIOBlocks.WIRELESS_CHARGER_ANTENNA.get());
        existingModelBlock(EIOBlocks.WIRELESS_CHARGER_ANTENNA_ADVANCED.get());
        blockModels.createTrivialCube(EIOBlocks.CREATIVE_POWER.get());
        existingModelBlock(EIOBlocks.MIND_KILLER.get());
        existingModelBlock(EIOBlocks.VACUUM_CHEST.get());
        existingModelBlock(EIOBlocks.XP_VACUUM.get());
        existingModelBlock(EIOBlocks.TRAVEL_ANCHOR.get());
        paintedBlock(EIOBlocks.PAINTED_TRAVEL_ANCHOR.get(), Blocks.DIRT, Direction.NORTH);

        // Solar Panels
        for (var entry : EIOBlocks.SOLAR_PANELS.entrySet()) {
            solarPanel(entry.getValue().get(), entry.getKey());
        }

        // Capacitor Banks
        for (var capacitorBank : EIOBlocks.CAPACITOR_BANKS.values()) {
            Block block = capacitorBank.get();
            Material texture = TextureMapping.getBlockTexture(block);
            Identifier model = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.PARTICLE)
                .customLoader(CompositeModelBuilder::new, composite -> composite
                    .child("overlay", EnderIO.rl("block/io_overlay"))
                    .inlineChild("block", ModelTemplates.CUBE_ALL, TextureMapping.cube(texture)))
                .build()
                .create(block, TextureMapping.particle(texture), blockModels.modelOutput);
            blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
            // Hand-written blockbench item model in src/main/resources.
            blockModels.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block.asItem()));
        }

        machineBlock(EIOBlocks.NIARD.get(), false);
        machineBlock(EIOBlocks.VAT.get(), false);

        // Obelisks
        existingModelBlock(EIOBlocks.XP_OBELISK.get());
        existingModelBlock(EIOBlocks.FARMING_STATION.get());
        existingModelBlock(EIOBlocks.INHIBITOR_OBELISK.get());
        existingModelBlock(EIOBlocks.AVERSION_OBELISK.get());
        existingModelBlock(EIOBlocks.RELOCATOR_OBELISK.get());
        existingModelBlock(EIOBlocks.ATTRACTOR_OBELISK.get());
        existingModelBlock(EIOBlocks.WEATHER_OBELISK.get());
    }

    private void registerFluids() {
        MultiVariant water = plainVariant(Identifier.withDefaultNamespace("block/water"));
        for (var fluidBlock : EIOFluids.FLUIDS.blocksRegister().getEntries()) {
            blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(fluidBlock.get(), water));
        }

        for (var item : EIOFluids.FLUIDS.itemsRegister().getEntries()) {
            if (item.get() instanceof BucketItem bucketItem) {
                bucketItem(bucketItem);
            }
        }
    }

    private void ladderBlock(Block block) {
        Identifier model = new ModelTemplate(Optional.of(Identifier.withDefaultNamespace("block/ladder")), Optional.empty(),
            TextureSlot.TEXTURE, TextureSlot.PARTICLE)
            .create(block, TextureMapping.defaultTexture(block).put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(block)),
                blockModels.modelOutput);
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(ROTATION_HORIZONTAL_FACING));
        blockModels.registerSimpleFlatItemModel(block);
    }

    private void paintedBlock(Block block, Block reference, Direction itemTextureRotation) {
        Identifier model = ExtendedModelTemplateBuilder.builder()
            .customLoader(PaintedBlockModelBuilder::new, loader -> loader.reference(reference).itemTextureRotation(itemTextureRotation))
            .build()
            .create(block, new TextureMapping(), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
    }

    private void resettingLever(Block lever) {
        MultiVariant off = plainVariant(ModelLocationUtils.getModelLocation(Blocks.LEVER));
        MultiVariant on = plainVariant(ModelLocationUtils.getModelLocation(Blocks.LEVER, "_on"));
        // Same dispatch as vanilla's lever.
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(lever)
            .with(BlockModelGenerators.createBooleanModelDispatch(BlockStateProperties.POWERED, on, off))
            .with(PropertyDispatch.modify(BlockStateProperties.ATTACH_FACE, BlockStateProperties.HORIZONTAL_FACING)
                .select(AttachFace.CEILING, Direction.NORTH, X_ROT_180.then(Y_ROT_180))
                .select(AttachFace.CEILING, Direction.EAST, X_ROT_180.then(Y_ROT_270))
                .select(AttachFace.CEILING, Direction.SOUTH, X_ROT_180)
                .select(AttachFace.CEILING, Direction.WEST, X_ROT_180.then(Y_ROT_90))
                .select(AttachFace.FLOOR, Direction.NORTH, NOP)
                .select(AttachFace.FLOOR, Direction.EAST, Y_ROT_90)
                .select(AttachFace.FLOOR, Direction.SOUTH, Y_ROT_180)
                .select(AttachFace.FLOOR, Direction.WEST, Y_ROT_270)
                .select(AttachFace.WALL, Direction.NORTH, X_ROT_90)
                .select(AttachFace.WALL, Direction.EAST, X_ROT_90.then(Y_ROT_90))
                .select(AttachFace.WALL, Direction.SOUTH, X_ROT_90.then(Y_ROT_180))
                .select(AttachFace.WALL, Direction.WEST, X_ROT_90.then(Y_ROT_270))));
        blockModels.registerSimpleItemModel(lever, Identifier.withDefaultNamespace("item/lever"));
    }

    private void pressurePlate(Block block) {
        String name = name(block);
        Material texture = name.startsWith("silent_")
            ? new Material(EnderIO.rl("block/" + name.substring("silent_".length())))
            : TextureMapping.getBlockTexture(block);
        TextureMapping textures = TextureMapping.defaultTexture(texture);
        MultiVariant up = plainVariant(ModelTemplates.PRESSURE_PLATE_UP.create(block, textures, blockModels.modelOutput));
        MultiVariant down = plainVariant(ModelTemplates.PRESSURE_PLATE_DOWN.create(block, textures, blockModels.modelOutput));
        blockModels.blockStateOutput.accept(BlockModelGenerators.createPressurePlate(block, up, down));
    }

    private void silentPressurePlate(Block block, Block vanillaBlock) {
        MultiVariant up = plainVariant(ModelLocationUtils.getModelLocation(vanillaBlock));
        MultiVariant down = plainVariant(ModelLocationUtils.getModelLocation(vanillaBlock, "_down"));
        blockModels.blockStateOutput.accept(BlockModelGenerators.createPressurePlate(block, up, down));
        blockModels.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(vanillaBlock));
    }

    private void silentWeightedPressurePlate(Block block, Block vanillaBlock) {
        MultiVariant up = plainVariant(ModelLocationUtils.getModelLocation(vanillaBlock));
        MultiVariant down = plainVariant(ModelLocationUtils.getModelLocation(vanillaBlock, "_down"));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
            .with(BlockModelGenerators.createEmptyOrFullDispatch(BlockStateProperties.POWER, 1, down, up)));
        blockModels.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(vanillaBlock));
    }

    private void fluidTank(Block block, boolean withBlockParent) {
        String name = name(block);
        ExtendedModelTemplateBuilder builder = ExtendedModelTemplateBuilder.builder();
        if (withBlockParent) {
            builder.parent(Identifier.withDefaultNamespace("block/block"));
        }
        Identifier model = builder
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .customLoader(CompositeModelBuilder::new, composite -> composite
                .child("tank", EnderIO.rl("block/" + name + "_body"))
                .child("overlay", EnderIO.rl("block/io_overlay")))
            .build()
            .create(block, TextureMapping.particle(new Material(EnderIO.rl("block/machine_side"))), blockModels.modelOutput);
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(ROTATION_HORIZONTAL_FACING));

        // TODO(26.3): The tank item was a BEWLR ("builtin/entity" parent). It needs a special item model from the client
        //  port; until then point at the hand-written item model.
        blockModels.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block.asItem()));
    }

    /**
     * Machine with the IO overlay composited on top. Progress machines switch to the {@code _active} model when powered.
     */
    private void machineBlock(Block block, boolean progress) {
        Identifier unpowered = ModelLocationUtils.getModelLocation(block);
        MultiVariant unpoweredModel = plainVariant(wrapMachineModel(block, unpowered));

        MultiVariantGenerator generator;
        if (progress) {
            MultiVariant poweredModel = plainVariant(wrapMachineModel(block, ModelLocationUtils.getModelLocation(block, "_active")));
            generator = MultiVariantGenerator.dispatch(block)
                .with(BlockModelGenerators.createBooleanModelDispatch(BlockStateProperties.POWERED, poweredModel, unpoweredModel));
        } else {
            generator = MultiVariantGenerator.dispatch(block, unpoweredModel);
        }

        blockModels.blockStateOutput.accept(generator.with(ROTATION_HORIZONTAL_FACING));
    }

    private Identifier wrapMachineModel(Block block, Identifier model) {
        String blockName = name(block);
        Material particle = blockName.equals("enchanter")
            ? new Material(EnderIO.rl("block/dark_steel_pressure_plate"))
            : new Material(Identifier.fromNamespaceAndPath(model.getNamespace(), "block/" + blockName + "_front"));

        ExtendedModelTemplate template = ExtendedModelTemplateBuilder.builder()
            .parent(Identifier.withDefaultNamespace("block/block"))
            .requiredTextureSlot(TextureSlot.PARTICLE)
            .customLoader(CompositeModelBuilder::new, composite -> composite
                .child("machine", model)
                .child("overlay", EnderIO.rl("block/io_overlay")))
            .build();
        return template.create(model.withSuffix("_combined"), TextureMapping.particle(particle), blockModels.modelOutput);
    }

    private void solarPanel(SolarPanelBlock block, SolarPanelTier tier) {
        String name = name(block);
        String tierName = tier.name().toLowerCase(Locale.ROOT);
        Material panel = new Material(EnderIO.rl("block/" + tierName + "_top"));
        Material side = new Material(EnderIO.rl("block/" + tierName + "_side"));

        MultiVariant baseModel = plainVariant(new ModelTemplate(Optional.of(EnderIO.rl("block/photovoltaic_cell_base")), Optional.empty(),
            PANEL, TextureSlot.SIDE).create(EnderIO.rl("block/" + name + "_base"),
            new TextureMapping().put(PANEL, panel).put(TextureSlot.SIDE, side), blockModels.modelOutput));
        MultiVariant sideModel = plainVariant(new ModelTemplate(Optional.of(EnderIO.rl("block/photovoltaic_cell_side")), Optional.empty(),
            TextureSlot.SIDE).create(EnderIO.rl("block/" + name + "_side"), new TextureMapping().put(TextureSlot.SIDE, side),
            blockModels.modelOutput));
        MultiVariant cornerModel = plainVariant(new ModelTemplate(Optional.of(EnderIO.rl("block/photovoltaic_cell_corner")), Optional.empty(),
            TextureSlot.SIDE).create(EnderIO.rl("block/" + name + "_corner"), new TextureMapping().put(TextureSlot.SIDE, side),
            blockModels.modelOutput));

        blockModels.blockStateOutput.accept(MultiPartGenerator.multiPart(block)
            .with(baseModel)
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.NORTH, true), sideModel)
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.EAST, true), sideModel.with(Y_ROT_90))
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.SOUTH, true), sideModel.with(Y_ROT_180))
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.WEST, true), sideModel.with(Y_ROT_270))
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.NORTH_EAST, true), cornerModel)
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.SOUTH_EAST, true), cornerModel.with(Y_ROT_90))
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.SOUTH_WEST, true), cornerModel.with(Y_ROT_180))
            .with(BlockModelGenerators.condition().term(SolarPanelBlock.NORTH_WEST, true), cornerModel.with(Y_ROT_270)));

        Identifier itemModel = new ModelTemplate(Optional.of(EnderIO.rl("item/photovoltaic_cell")), Optional.empty(), PANEL, TextureSlot.SIDE)
            .create(block.asItem(), new TextureMapping().put(PANEL, panel).put(TextureSlot.SIDE, side), blockModels.modelOutput);
        blockModels.registerSimpleItemModel(block, itemModel);
    }

    private void existingModelBlock(Block block) {
        existingModelBlock(block, ModelLocationUtils.getModelLocation(block));
    }

    private void existingModelBlock(Block block, Identifier model) {
        blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
    }

    // endregion

    // region Items

    private void registerItems() {
        // Alloys
        flat(EIOItems.CONDUCTIVE_ALLOY_INGOT.get());
        flat(EIOItems.ENERGETIC_ALLOY_INGOT.get());
        flat(EIOItems.VIBRANT_ALLOY_INGOT.get());
        flat(EIOItems.REDSTONE_ALLOY_INGOT.get());
        flat(EIOItems.PULSATING_ALLOY_INGOT.get());
        flat(EIOItems.DARK_STEEL_INGOT.get());
        flat(EIOItems.SOULARIUM_INGOT.get());
        flat(EIOItems.END_STEEL_INGOT.get());

        flat(EIOItems.CONDUCTIVE_ALLOY_NUGGET.get());
        flat(EIOItems.ENERGETIC_ALLOY_NUGGET.get());
        flat(EIOItems.VIBRANT_ALLOY_NUGGET.get());
        flat(EIOItems.REDSTONE_ALLOY_NUGGET.get());
        flat(EIOItems.PULSATING_ALLOY_NUGGET.get());
        flat(EIOItems.DARK_STEEL_NUGGET.get());
        flat(EIOItems.SOULARIUM_NUGGET.get());
        flat(EIOItems.END_STEEL_NUGGET.get());

        // Grinding Balls
        flat(EIOItems.CONDUCTIVE_ALLOY_BALL.get());
        flat(EIOItems.ENERGETIC_ALLOY_BALL.get());
        flat(EIOItems.VIBRANT_ALLOY_BALL.get());
        flat(EIOItems.REDSTONE_ALLOY_BALL.get());
        flat(EIOItems.PULSATING_ALLOY_BALL.get());
        flat(EIOItems.DARK_STEEL_BALL.get());
        flat(EIOItems.SOULARIUM_BALL.get());
        flat(EIOItems.END_STEEL_BALL.get());

        // Crafting Components
        flat(EIOItems.SILICON.get());
        flat(EIOItems.GRAINS_OF_INFINITY.get());
        flat(EIOItems.INFINITY_ROD.get());
        flat(EIOItems.CONDUIT_BINDER_COMPOSITE.get());
        flat(EIOItems.CONDUIT_BINDER.get());

        flat(EIOItems.GEAR_IRON.get());
        flat(EIOItems.GEAR_ENERGIZED.get());
        flat(EIOItems.GEAR_VIBRANT.get());
        flat(EIOItems.GEAR_DARK_STEEL.get());

        flat(EIOItems.ZOMBIE_ELECTRODE.get());
        flat(EIOItems.Z_LOGIC_CONTROLLER.get());
        sameModelAs(EIOItems.FRANK_N_ZOMBIE.get(), EIOItems.Z_LOGIC_CONTROLLER.get());
        flat(EIOItems.ENDER_RESONATOR.get());
        sameModelAs(EIOItems.SENTIENT_ENDER.get(), EIOItems.ENDER_RESONATOR.get());
        flat(EIOItems.SKELETAL_CONTRACTOR.get());
        flat(EIOItems.GUARDIAN_DIODE.get());
        flat(EIOItems.SUSPICIOUS_SEED.get());

        // Capacitors
        flat(EIOItems.BASIC_CAPACITOR.get());
        flat(EIOItems.DOUBLE_LAYER_CAPACITOR.get());
        flat(EIOItems.OCTADIC_CAPACITOR.get());
        flat(EIOItems.LOOT_CAPACITOR.get()); // TODO: Multiple variants of loot capacitor.

        // Crystals
        flat(EIOItems.PULSATING_CRYSTAL.get());
        flat(EIOItems.VIBRANT_CRYSTAL.get());
        flat(EIOItems.ENDER_CRYSTAL.get());
        flat(EIOItems.ENTICING_CRYSTAL.get());
        flat(EIOItems.WEATHER_CRYSTAL.get());
        flat(EIOItems.PRESCIENT_CRYSTAL.get());

        // Powders and Fragments
        flat(EIOItems.POWDERED_COAL.get());
        flat(EIOItems.POWDERED_IRON.get());
        flat(EIOItems.POWDERED_GOLD.get());
        flat(EIOItems.POWDERED_COPPER.get());
        flat(EIOItems.POWDERED_TIN.get());
        flat(EIOItems.POWDERED_ENDER_PEARL.get());
        flat(EIOItems.POWDERED_OBSIDIAN.get());
        flat(EIOItems.POWDERED_LAPIS_LAZULI.get());
        flat(EIOItems.POWDERED_QUARTZ.get());
        flat(EIOItems.PRESCIENT_POWDER.get());
        flat(EIOItems.VIBRANT_POWDER.get());
        flat(EIOItems.PULSATING_POWDER.get());
        flat(EIOItems.ENDER_CRYSTAL_POWDER.get());
        flat(EIOItems.PHOTOVOLTAIC_COMPOSITE.get());
        flat(EIOItems.SOUL_POWDER.get());
        flat(EIOItems.CONFUSION_POWDER.get());
        flat(EIOItems.WITHERING_POWDER.get());

        // Misc Materials
        flat(EIOItems.PHOTOVOLTAIC_PLATE.get());
        flat(EIOItems.NUTRITIOUS_STICK.get());
        flat(EIOItems.PLANT_MATTER_GREEN.get());
        flat(EIOItems.PLANT_MATTER_BROWN.get());
        flat(EIOItems.GLIDER_WING.get());
        flat(EIOItems.ANIMAL_TOKEN.get());
        flat(EIOItems.MONSTER_TOKEN.get());
        flat(EIOItems.PLAYER_TOKEN.get());
        fakeBlock(EIOItems.BROKEN_SPAWNER.get());

        // Gliders
        flat(EIOItems.GLIDER.get());

        // Fun: renaming Enderios to "soiredne" flips it.
        // Was a custom item property (case-insensitive); now a vanilla component select (exact, case-sensitive match).
        itemModels.itemModelOutput.accept(EIOItems.ENDERIOS.get(), ItemModelUtils.select(new ComponentContents<>(DataComponents.CUSTOM_NAME),
            flatModel(EIOItems.ENDERIOS.get()),
            ItemModelUtils.when(Component.literal("soiredne"), flatModel(EnderIO.rl("item/soiredne")))));

        // Tools
        // Soul vial was a custom item property backed by the soul capability; filled vials carry the SOUL component.
        itemModels.itemModelOutput.accept(EIOItems.SOUL_VIAL.get(), ItemModelUtils.conditional(
            ItemModelUtils.hasComponent(EIODataComponents.SOUL),
            flatModel(EnderIO.rl("item/soul_vial_filled")),
            flatModel(EIOItems.SOUL_VIAL.get())));

        // TODO(26.3): Was "has fluid" through the fluid capability. Assumes the item fluid handler removes the component
        //  when the vial is emptied; otherwise this needs a custom ConditionalItemModelProperty from the client port.
        itemModels.itemModelOutput.accept(EIOItems.VOID_VIAL.get(), ItemModelUtils.conditional(
            ItemModelUtils.hasComponent(EIODataComponents.ITEM_FLUID_CONTENT),
            flatModel(EnderIO.rl("item/void_vial_filled")),
            flatModel(EIOItems.VOID_VIAL.get())));

        flat(EIOItems.EXPERIENCE_ROD.get());
        flat(EIOItems.YETA_WRENCH.get());
        flat(EIOItems.COORDINATE_SELECTOR.get());
        flat(EIOItems.LOCATION_PRINTOUT.get());
        flat(EIOItems.LEVITATION_STAFF.get());
        flat(EIOItems.TRAVEL_STAFF.get());
        flat(EIOItems.ELECTROMAGNET.get());
        flat(EIOItems.COLD_FIRE_IGNITER.get());

        // Conduit probe: switches texture with the PROBE_STATE component.
        itemModels.itemModelOutput.accept(EIOItems.CONDUIT_PROBE.get(), ItemModelUtils.select(
            new ComponentContents<>(EIODataComponents.PROBE_STATE),
            flatModel(EIOItems.CONDUIT_PROBE.get(), EnderIO.rl("item/conduit_probe_probe")),
            ItemModelUtils.when(ConduitProbeItem.State.COPY_PASTE, flatModel(EnderIO.rl("item/conduit_probe_copy")))));

        itemModels.generateFlatItem(EIOItems.DARK_STEEL_SWORD.get(), ModelTemplates.FLAT_HANDHELD_ITEM);

        // Conduit item: hand-written model in src/main/resources (custom "enderio:conduit_item" loader).
        // TODO(26.3): The conduit item model likely becomes a custom ItemModel in the client port.
        plain(EIOItems.CONDUIT.get(), ModelLocationUtils.getModelLocation(EIOItems.CONDUIT.get()));

        // Filters
        flat(EIOItems.BASIC_ITEM_FILTER.get());
        flat(EIOItems.BIG_ITEM_FILTER.get());
        flat(EIOItems.ADVANCED_ITEM_FILTER.get());
        flat(EIOItems.BIG_ADVANCED_ITEM_FILTER.get());
        flat(EIOItems.LIMITED_ITEM_FILTER.get());

        flat(EIOItems.BASIC_FLUID_FILTER.get());

        flat(EIOItems.BASIC_SOUL_FILTER.get());

        flat(EIOItems.REDSTONE_FILTER_BASE.get());
        flat(EIOItems.NOT_FILTER.get());
        flat(EIOItems.OR_FILTER.get());
        flat(EIOItems.AND_FILTER.get());
        flat(EIOItems.NOR_FILTER.get());
        flat(EIOItems.NAND_FILTER.get());
        flat(EIOItems.XOR_FILTER.get());
        flat(EIOItems.XNOR_FILTER.get());
        flat(EIOItems.TLATCH_FILTER.get());
        flat(EIOItems.COUNT_FILTER.get());
        flat(EIOItems.SENSOR_FILTER.get());
        flat(EIOItems.TIMER_FILTER.get());

        // Conduit facades
        facade(EIOItems.CONDUIT_FACADE.get());
        facade(EIOItems.TRANSPARENT_CONDUIT_FACADE.get());
        facade(EIOItems.HARDENED_CONDUIT_FACADE.get());
        facade(EIOItems.TRANSPARENT_HARDENED_CONDUIT_FACADE.get());

        // Creative Tab Icon
        flat(EIOItems.CREATIVE_ICON.get());

        // Block items not covered by the block generators default to their block model (ModelProvider fills them in).
    }

    private void flat(Item item) {
        itemModels.generateFlatItem(item, ModelTemplates.FLAT_ITEM);
    }

    private void plain(Item item, Identifier model) {
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(model));
    }

    private void sameModelAs(Item item, Item modelDonor) {
        plain(item, ModelLocationUtils.getModelLocation(modelDonor));
    }

    /** Creates (if needed) and references a flat model at {@code <ns>:item/<item>}. */
    private ItemModel.Unbaked flatModel(Item item) {
        return ItemModelUtils.plainModel(itemModels.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
    }

    /** A flat model at the item's own location using the given texture. */
    private ItemModel.Unbaked flatModel(Item item, Identifier texture) {
        return ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(item, TextureMapping.layer0(new Material(texture)),
            itemModels.modelOutput));
    }

    /** A flat model at {@code modelAndTexture}, using the same path as its texture. */
    private ItemModel.Unbaked flatModel(Identifier modelAndTexture) {
        return ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(modelAndTexture,
            TextureMapping.layer0(new Material(modelAndTexture)), itemModels.modelOutput));
    }

    /** Item rendered as a cube with its item texture on all sides. */
    private void fakeBlock(Item item) {
        Identifier model = ModelTemplates.CUBE_ALL.create(item, TextureMapping.cube(TextureMapping.getItemTexture(item)), itemModels.modelOutput);
        plain(item, model);
    }

    private void facade(Item item) {
        Identifier model = ExtendedModelTemplateBuilder.builder()
            .customLoader(FacadeItemModelBuilder::new, loader -> loader.model(BuiltInRegistries.ITEM.getKey(item).getPath()))
            .build()
            .create(item, new TextureMapping(), itemModels.modelOutput);
        plain(item, model);
    }

    private void bucketItem(BucketItem item) {
        var textures = new DynamicFluidContainerModel.Textures(
            Optional.empty(),
            Optional.of(new Material(Identifier.withDefaultNamespace("item/bucket"))),
            Optional.of(new Material(Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, "item/mask/bucket_fluid"))),
            Optional.empty());
        // Same textures as NeoForge's "neoforge:item/bucket" model, which the 1.21.1 models used as parent.
        itemModels.itemModelOutput.accept(item, new DynamicFluidContainerModel.Unbaked(textures, item.content, false, true, true));
    }

    // endregion

    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
