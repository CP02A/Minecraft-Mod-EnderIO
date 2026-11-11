package com.enderio.enderio.foundation.block;

import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import com.enderio.enderio.foundation.block.entity.Wrenchable;
import com.enderio.enderio.foundation.tag.EIOTags;
import net.minecraft.world.InteractionResult;

public class WrenchableBlockHandler {
    /**
     * Called when an item is used on a block.
     *
     * @return the result to stop the use with, or null to continue.
     */
    @Nullable
    public static InteractionResult onItemUse(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();

        if (!stack.is(EIOTags.Items.WRENCH)) {
            return null;
        }

        if (level.getBlockEntity(context.getClickedPos()) instanceof Wrenchable blockEntity) {
            var result = blockEntity.onWrenched(context);
            if (result != InteractionResult.TRY_WITH_EMPTY_HAND) {
                return result;
            }
        }

        return null;
    }
}
