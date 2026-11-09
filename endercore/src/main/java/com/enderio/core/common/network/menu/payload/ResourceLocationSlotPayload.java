package com.enderio.core.common.network.menu.payload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public record ResourceLocationSlotPayload(Identifier value) implements SlotPayload {

    public static final StreamCodec<RegistryFriendlyByteBuf, ResourceLocationSlotPayload> STREAM_CODEC = Identifier.STREAM_CODEC
            .map(ResourceLocationSlotPayload::new, ResourceLocationSlotPayload::value)
            .cast();

    @Override
    public SlotPayloadType type() {
        return SlotPayloadType.RESOURCE_LOCATION;
    }
}
