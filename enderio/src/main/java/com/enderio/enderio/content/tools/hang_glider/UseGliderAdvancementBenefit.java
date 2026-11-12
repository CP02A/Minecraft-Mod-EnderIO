package com.enderio.enderio.content.tools.hang_glider;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Prediction;
import com.enderio.enderio.EnderIO;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.Map;

public class UseGliderAdvancementBenefit {

    public static final Identifier USE_GLIDER_ADVANCEMENT = EnderIO.rl("adventure/use_glider");

    public static final Map<Integer, Item> PLAYER_BOUND_GLIDERS = new HashMap<>();
    public static void onEarnAdvancement(Player player, AdvancementHolder advancement) {
        if (advancement.id().equals(USE_GLIDER_ADVANCEMENT)) {
            Item item = PLAYER_BOUND_GLIDERS.get(player.getUUID().hashCode());
            if (item != null && !player.addItem(item.getDefaultInstance())) {
                player.getInventory().placeItemBackInInventory(item.getDefaultInstance(), Prediction.SERVER_ONLY);
            }
        }
    }
}
