package com.enderio.enderio.content.paint.block.entity;

import com.enderio.core.platform.Services;
import com.enderio.enderio.content.paint.PaintUtils;
import com.enderio.enderio.foundation.EIONBTKeys;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.enderio.core.platform.EnderModelData;
import com.enderio.core.platform.EnderModelDataProvider;
import com.enderio.core.platform.EnderModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

public class SinglePaintedBlockEntity extends BlockEntity implements PaintedBlockEntity, EnderModelDataProvider {

    @Nullable
    protected Block paint;

    public static final EnderModelProperty<Block> PAINT = PaintedBlockEntity.createAndRegisterModelProperty("paint");

    public SinglePaintedBlockEntity(BlockPos worldPosition, BlockState blockState) {
        super(EIOBlockEntities.SINGLE_PAINTED.get(), worldPosition, blockState);
    }

    protected SinglePaintedBlockEntity(BlockEntityType<?> blockEntityType, BlockPos worldPosition, BlockState blockState) {
        super(blockEntityType, worldPosition, blockState);
    }

    public void setPrimaryPaint(@Nullable Block paint) {
        this.paint = paint;
        setChanged();
    }

    @Override
    public Optional<Block> getPrimaryPaint() {
        return Optional.ofNullable(paint);
    }

    @SuppressWarnings("DataFlowIssue")
    @Override
    public EnderModelData getEnderModelData() {
        return EnderModelData.builder()
            .with(PAINT, paint)
            .build();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        Block oldPaint = paint;

        loadWithComponents(input);
        if (oldPaint != paint) {
            Services.BLOCK_ENTITIES.requestModelDataUpdate(this);
            if (level != null) {
                level.setBlock(getBlockPos(), level.getBlockState(getBlockPos()), 9);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        readPaint(input);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookupProvider) {
        return saveCustomOnly(lookupProvider);
    }

    // TODO: HOUSEKEEPING?: This should probably be converted to a capability.
    protected void readPaint(ValueInput input) {
        input.getString(EIONBTKeys.PAINT).ifPresent(paintId -> {
            paint = PaintUtils.getBlockFromRL(paintId);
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
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        writePaint(output);
    }

    protected void writePaint(ValueOutput output) {
        if (paint != null) {
            output.putString(EIONBTKeys.PAINT, Objects.requireNonNull(BuiltInRegistries.BLOCK.getKey(paint)).toString());
        }
    }
}
