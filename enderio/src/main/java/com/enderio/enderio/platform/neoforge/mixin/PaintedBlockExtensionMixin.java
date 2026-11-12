package com.enderio.enderio.platform.neoforge.mixin;

import org.spongepowered.asm.mixin.Unique;
import com.enderio.enderio.content.paint.block.PaintedBlock;
import com.enderio.enderio.content.paint.block.PaintedCraftingTableBlock;
import com.enderio.enderio.content.paint.block.PaintedFenceBlock;
import com.enderio.enderio.content.paint.block.PaintedFenceGateBlock;
import com.enderio.enderio.content.paint.block.PaintedRedstoneBlock;
import com.enderio.enderio.content.paint.block.PaintedSandBlock;
import com.enderio.enderio.content.paint.block.PaintedSlabBlock;
import com.enderio.enderio.content.paint.block.PaintedStairBlock;
import com.enderio.enderio.content.paint.block.PaintedTrapDoorBlock;
import com.enderio.enderio.content.paint.block.PaintedWallBlock;
import com.enderio.enderio.content.paint.block.PaintedWoodenPressurePlateBlock;
import com.enderio.enderio.content.paint.block.SinglePaintedBlock;
import com.enderio.enderio.content.travel.travel_anchor.PaintedTravelAnchorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * The NeoForge {@link IBlockExtension} overrides of Ender IO's painted blocks, which used to be defaults on
 * {@link PaintedBlock}: friction, sound type and fluid overlay follow the paint, and faces may be culled by neighbours.
 * Keep the target list in sync with the classes implementing {@link PaintedBlock}.
 */
@Mixin({ PaintedCraftingTableBlock.class, PaintedFenceBlock.class, PaintedFenceGateBlock.class,
    PaintedRedstoneBlock.class, PaintedSandBlock.class, PaintedSlabBlock.class, PaintedStairBlock.class,
    PaintedTrapDoorBlock.class, PaintedWallBlock.class, PaintedWoodenPressurePlateBlock.class,
    SinglePaintedBlock.class, PaintedTravelAnchorBlock.class })
public abstract class PaintedBlockExtensionMixin implements IBlockExtension {

    @Unique
    private PaintedBlock enderio$painted() {
        return (PaintedBlock) this;
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return enderio$painted().getPaintState(level, pos).getFriction(level, pos, entity);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return enderio$painted().getPaintState(level, pos).getSoundType(level, pos, entity);
    }

    @Override
    public boolean shouldDisplayFluidOverlay(BlockState state, BlockAndLightGetter level, BlockPos pos,
        FluidState fluidState) {
        return enderio$painted().getPaintState(level, pos).shouldDisplayFluidOverlay(level, pos, fluidState);
    }

    @Override
    public boolean supportsExternalFaceHiding(BlockState state) {
        return true;
    }
}
