package com.enderio.enderio.content.paint.block.entity;

import com.enderio.core.platform.Services;
import com.enderio.enderio.content.paint.PaintUtils;
import com.enderio.enderio.foundation.EIONBTKeys;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

public class DoublePaintedBlockEntity extends SinglePaintedBlockEntity {

    @Nullable
    private Block paint2;

    public static final EnderModelProperty<Block> PAINT2 = PaintedBlockEntity.createAndRegisterModelProperty("paint2");

    public DoublePaintedBlockEntity(BlockPos worldPosition, BlockState blockState) {
        super(EIOBlockEntities.DOUBLE_PAINTED.get(), worldPosition, blockState);
    }

    @Override
    public boolean hasSecondaryPaint() {
        return true;
    }

    @Override
    public Optional<Block> getSecondaryPaint() {
        return Optional.ofNullable(paint2);
    }

    public void setSecondaryPaint(@Nullable Block paint) {
        this.paint2 = paint;
        setChanged();
    }

    @SuppressWarnings("DataFlowIssue")
    @Override
    public EnderModelData getEnderModelData() {
        return EnderModelData.builder()
            .with(PAINT, paint)
            .with(PAINT2, paint2)
            .build();
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        Block oldPaint = getSecondaryPaint().orElse(null);
        super.onDataPacket(net, input);

        if (oldPaint != paint2) {
            Services.BLOCK_ENTITIES.requestModelDataUpdate(this);
            if (level != null) {
                level.setBlock(getBlockPos(), level.getBlockState(getBlockPos()), 9);
            }
        }
    }

    @Override
    protected void readPaint(ValueInput input) {
        super.readPaint(input);

        input.getString(EIONBTKeys.PAINT_2).ifPresent(paintId -> {
            paint2 = PaintUtils.getBlockFromRL(paintId);
            if (level != null) {
                if (level.isClientSide()) {
                    Services.BLOCK_ENTITIES.requestModelDataUpdate(this);
                    level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(),
                        Block.UPDATE_NEIGHBORS + Block.UPDATE_CLIENTS);
                }
            }
        });
    }

    @Override
    protected void writePaint(ValueOutput output) {
        super.writePaint(output);

        if (paint2 != null) {
            output.putString(EIONBTKeys.PAINT_2, Objects.requireNonNull(BuiltInRegistries.BLOCK.getKey(paint2)).toString());
        }
    }
}
