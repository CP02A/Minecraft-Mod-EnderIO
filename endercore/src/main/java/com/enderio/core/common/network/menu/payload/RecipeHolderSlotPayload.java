package com.enderio.core.common.network.menu.payload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Carries a full recipe. Clients no longer receive the recipe list, so recipes can't be looked up by id client-side.
 */
public record RecipeHolderSlotPayload(RecipeHolder<?> value) implements SlotPayload {

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeHolderSlotPayload> STREAM_CODEC = RecipeHolder.STREAM_CODEC
            .map(RecipeHolderSlotPayload::new, RecipeHolderSlotPayload::value);

    @Override
    public SlotPayloadType type() {
        return SlotPayloadType.RECIPE_HOLDER;
    }
}
