package com.enderio.enderio.foundation.datamap;

import com.enderio.core.platform.Services;
import com.enderio.core.platform.EnderDataMap;
import com.enderio.core.platform.DataMapSpec;
import com.enderio.enderio.EnderIO;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;

import java.util.Map;

public class VatReagent {
    public static final ExtraCodecs.StrictUnboundedMapCodec<TagKey<Item>, Double> CODEC = ExtraCodecs.strictUnboundedMap(TagKey.hashedCodec(Registries.ITEM),
        Codec.DOUBLE);

    public static final EnderDataMap<Item, Map<TagKey<Item>, Double>> DATA_MAP = Services.DATA_MAPS.register(DataMapSpec
        .of(EnderIO.rl("vat_reagent"), Registries.ITEM, CODEC)
        .synced(CODEC, true)
        .withRemover());

}
