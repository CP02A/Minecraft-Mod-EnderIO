package com.enderio.enderio.foundation.datamap;

import com.enderio.core.platform.Services;
import com.enderio.core.platform.EnderDataMap;
import com.enderio.core.platform.DataMapSpec;
import com.enderio.enderio.EnderIO;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.block.Block;

import java.util.Map;

public class RangeExtender {
    public static final ExtraCodecs.StrictUnboundedMapCodec<TagKey<Block>, Integer> CODEC = ExtraCodecs
            .strictUnboundedMap(TagKey.hashedCodec(Registries.BLOCK), Codec.INT);

    public static final EnderDataMap<Block, Map<TagKey<Block>, Integer>> DATA_MAP = Services.DATA_MAPS.register(DataMapSpec
            .of(EnderIO.rl("range_extender"), Registries.BLOCK, CODEC)
            .synced(CODEC, true)
            .withRemover());
}
