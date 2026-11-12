package com.enderio.core.fabric.clientgametest;

import com.enderio.core.fabric.gametest.EnderCoreGameTestMod;
import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.client.LevelAwareBlockStateModel;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A level-aware block state model written like Ender IO's painted block model: it shows the model of the block in the
 * {@link EnderCoreGameTestMod#PAINT} model data of the block entity, read with
 * {@code ClientServices.CLIENT.getModelData}, and nothing without it. Blockstate file:
 * {@code {"variants": {"": {"type": "endercore_gametest:model_data_test"}}}} (NeoForge's key, as Ender IO's generated
 * files).
 * <p>
 * On screen this covers the Fabric chain: registration ({@code CustomUnbakedBlockStateModel} + the {@code "type"} key
 * rename), {@code FabricBlockStateModel#emitQuads} with the level, and the block entity render data.
 */
public final class ModelDataTestModel implements LevelAwareBlockStateModel {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "model_data_test");

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
        List<BlockStateModelPart> parts) {
        Block paint = ClientServices.CLIENT.getModelData(level, pos).get(EnderCoreGameTestMod.PAINT);
        if (paint != null) {
            model(paint).collectParts(random, parts);
        }
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        EnderModelData data = ClientServices.CLIENT.getModelData(level, pos);
        Block paint = data.get(EnderCoreGameTestMod.PAINT);
        return paint != null ? model(paint).particleMaterial() : particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial() {
        return model(Blocks.STONE).particleMaterial();
    }

    @Override
    public int materialFlags() {
        return 0;
    }

    private static BlockStateModel model(Block block) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(block.defaultBlockState());
    }

    public record Unbaked() implements BlockStateModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new ModelDataTestModel();
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
        }
    }
}
