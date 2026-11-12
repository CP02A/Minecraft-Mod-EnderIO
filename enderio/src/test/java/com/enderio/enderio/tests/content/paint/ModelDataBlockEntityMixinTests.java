package com.enderio.enderio.tests.content.paint;

import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.neoforge.NeoForgeModelData;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.paint.block.entity.DoublePaintedBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.Set;

/**
 * NeoForge's {@code getModelData} of Ender IO block entities comes from
 * {@code platform.neoforge.mixin.ModelDataBlockEntityMixin}; check that it applies to every
 * {@link EnderModelDataProvider} and passes the shared model data through.
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class ModelDataBlockEntityMixinTests {

    @Test
    public void everyModelDataProviderHasTheNeoForgeHook(MinecraftServer server) throws NoSuchMethodException {
        Set<Class<?>> providers = new HashSet<>();
        for (var block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof EntityBlock entityBlock)
                    || !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(EnderIO.MOD_ID)) {
                continue;
            }

            BlockEntity blockEntity;
            try {
                blockEntity = entityBlock.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            } catch (RuntimeException e) {
                continue;
            }

            if (blockEntity instanceof EnderModelDataProvider) {
                providers.add(blockEntity.getClass());
            }
        }

        Assertions.assertTrue(providers.contains(SinglePaintedBlockEntity.class));
        Assertions.assertTrue(providers.contains(DoublePaintedBlockEntity.class));
        for (Class<?> type : providers) {
            Class<?> declaring = type.getMethod("getModelData").getDeclaringClass();
            Assertions.assertFalse(declaring.isInterface(), type.getName() + " has no getModelData override");
            Assertions.assertTrue(EnderModelDataProvider.class.isAssignableFrom(declaring), type.getName());
        }
    }

    @Test
    public void modelDataIsWrapped(MinecraftServer server) {
        var blockEntity = new DoublePaintedBlockEntity(BlockPos.ZERO,
            com.enderio.enderio.init.EIOBlocks.PAINTED_SLAB.get().defaultBlockState());
        blockEntity.setPrimaryPaint(Blocks.STONE);

        ModelData data = blockEntity.getModelData();
        var unwrapped = NeoForgeModelData.unwrap(data);
        Assertions.assertEquals(Blocks.STONE, unwrapped.get(SinglePaintedBlockEntity.PAINT));
        Assertions.assertTrue(unwrapped.has(DoublePaintedBlockEntity.PAINT2));
        Assertions.assertNull(unwrapped.get(DoublePaintedBlockEntity.PAINT2));

        Assertions.assertSame(ModelData.EMPTY, NeoForgeModelData.wrap(com.enderio.core.platform.EnderModelData.EMPTY));
    }
}
