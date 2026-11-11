package com.enderio.enderio.foundation.integrations;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import com.enderio.enderio.foundation.block.entity.Wrenchable;
import com.enderio.enderio.foundation.tag.EIOTags;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.TriState;

public class WrenchCompat {
    /**
     * Called when a player right-clicks a block.
     *
     * @return true if the block must be used and the item must not (other mods' wrenches on Ender IO blocks).
     */
    public static boolean onRightClickBlock(Player player, InteractionHand hand, Level level, BlockPos pos) {
        ItemStack itemInHand = player.getItemInHand(hand);
        // @formatter:off
        return itemInHand.is(EIOTags.Items.WRENCH)
            && !itemInHand.is(EIOItems.YETA_WRENCH.get())
            && level.getBlockEntity(pos) instanceof Wrenchable;
        // @formatter:on
    }
}
