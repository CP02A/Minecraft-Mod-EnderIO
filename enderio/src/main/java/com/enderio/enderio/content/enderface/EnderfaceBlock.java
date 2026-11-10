package com.enderio.enderio.content.enderface;

import com.enderio.enderio.api.travel.TravelTargetApi;
import com.enderio.enderio.foundation.block.EIOEntityBlock;
import com.enderio.enderio.init.EIOBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

public class EnderfaceBlock extends EIOEntityBlock<EnderfaceBlockEntity> {

    public EnderfaceBlock(Properties properties) {
        super(EIOBlockEntities.ENDERFACE::get, properties);
    }


}
