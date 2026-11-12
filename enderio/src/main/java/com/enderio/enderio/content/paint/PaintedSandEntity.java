package com.enderio.enderio.content.paint;

import net.minecraft.server.level.ServerLevel;
import com.enderio.enderio.foundation.EIONBTKeys;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOEntities;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Falling painted sand. The paint lives in {@link #blockData} (the block entity's saved data) on the server and
 * reaches clients as synched entity data ({@link #DATA_PAINT}, the paint block's id or ""), which is sent together
 * with the spawn packet.
 */
public class PaintedSandEntity extends FallingBlockEntity {
    private static final EntityDataAccessor<String> DATA_PAINT = SynchedEntityData.defineId(PaintedSandEntity.class,
        EntityDataSerializers.STRING);

    public PaintedSandEntity(EntityType<? extends FallingBlockEntity> type, Level level) {
        super(type, level);
    }

    public PaintedSandEntity(Level level, double x, double y, double z, BlockState state) {
        super(level, x, y, z, state);
    }

    @Override
    public EntityType<?> getType() {
        return EIOEntities.PAINTED_SAND.get();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PAINT, "");
    }

    @Nullable
    public Block getPaint() {
        if (blockData != null) {
            return PaintUtils.getBlockFromRL(blockData.getStringOr(EIONBTKeys.PAINT, ""));
        }
        return null;
    }

    public void setPaint(Block block) {
        if (blockData == null) {
            blockData = new CompoundTag();
        }

        blockData.putString(EIONBTKeys.PAINT, Objects.requireNonNull(BuiltInRegistries.BLOCK.getKey(block)).toString());
        syncPaint();
    }

    /**
     * Sets the saved data of the falling block entity (including its paint) and syncs the paint to clients. Call
     * before the entity is added to the level.
     */
    public void setBlockData(@Nullable CompoundTag blockData) {
        this.blockData = blockData;
        syncPaint();
    }

    private void syncPaint() {
        Block block = getPaint();
        entityData.set(DATA_PAINT, block != null ? BuiltInRegistries.BLOCK.getKey(block).toString() : "");
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        syncPaint();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PAINT.equals(accessor) && level().isClientSide()) {
            // As the spawn data did before: the client keeps the paint in blockData, where getPaint() reads it.
            Identifier id = Identifier.tryParse(entityData.get(DATA_PAINT));
            Block block = id != null ? BuiltInRegistries.BLOCK.getValue(id) : Blocks.AIR;
            if (block != Blocks.AIR) {
                setPaint(block);
            }
        }
    }

    @Nullable
    @Override
    public ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, float offsetY) {
        if (!stack.isEmpty() && blockData != null) {
            stack.set(EIODataComponents.BLOCK_PAINT, BlockPaintData.of(getPaint()));
        }

        return super.spawnAtLocation(level, stack, offsetY);
    }
}
