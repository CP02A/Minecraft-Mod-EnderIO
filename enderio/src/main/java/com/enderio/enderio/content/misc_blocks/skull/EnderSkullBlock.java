package com.enderio.enderio.content.misc_blocks.skull;

import com.enderio.enderio.foundation.block.entity.EnderSkullBlockEntity;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class EnderSkullBlock extends SkullBlock {

    public EnderSkullBlock(Properties properties) {
        super(EIOSkulls.ENDERMAN, properties);
    }

    public enum EIOSkulls implements Type {
        ENDERMAN;

        private final String serializedName;

        EIOSkulls() {
            // Skull types share one global name map (decoded by the minecraft:head item model): use a mod-specific name.
            this.serializedName = "enderio_" + name().toLowerCase(Locale.ROOT);
            Type.TYPES.put(serializedName, this);
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnderSkullBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return level.isClientSide() ? createTickerHelper(blockEntityType, EIOBlockEntities.ENDER_SKULL.get(), EnderSkullBlockEntity::animation) : null;
    }
}
