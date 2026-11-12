package com.enderio.enderio.tests.content.paint;

import com.enderio.enderio.content.paint.block.PaintedBlock;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * The NeoForge block hooks of painted blocks come from {@code platform.neoforge.mixin.PaintedBlockExtensionMixin};
 * check that it applies to every painted block (its target list must follow the {@link PaintedBlock} classes).
 */
@ExtendWith(EphemeralTestServerProvider.class)
public class PaintedBlockExtensionMixinTests {

    @Test
    public void everyPaintedBlockHasTheNeoForgeHooks(MinecraftServer server) throws NoSuchMethodException {
        var paintedBlocks = BuiltInRegistries.BLOCK.stream()
            .filter(block -> block instanceof PaintedBlock)
            .toList();
        Assertions.assertFalse(paintedBlocks.isEmpty());
        Assertions.assertTrue(paintedBlocks.contains(EIOBlocks.PAINTED_FENCE.get()));

        for (var block : paintedBlocks) {
            Class<?> type = block.getClass();
            while (type.getSuperclass() != null && PaintedBlock.class.isAssignableFrom(type.getSuperclass())) {
                type = type.getSuperclass();
            }

            String name = type.getName();
            Assertions.assertDoesNotThrow(() -> block.getClass().getMethod("getFriction", BlockState.class,
                LevelReader.class, BlockPos.class, Entity.class), name);
            Assertions.assertEquals(type, type.getDeclaredMethod("getFriction", BlockState.class, LevelReader.class,
                BlockPos.class, Entity.class).getDeclaringClass(), name);
            Assertions.assertNotNull(type.getDeclaredMethod("getSoundType", BlockState.class, LevelReader.class,
                BlockPos.class, Entity.class), name);
            Assertions.assertNotNull(type.getDeclaredMethod("shouldDisplayFluidOverlay", BlockState.class,
                BlockAndLightGetter.class, BlockPos.class, FluidState.class), name);
            Assertions.assertNotNull(type.getDeclaredMethod("supportsExternalFaceHiding", BlockState.class), name);
        }
    }
}
