package com.enderio.enderio.compat.vanilla;

import com.enderio.core.platform.BlockLookup;
import com.enderio.enderio.api.soul.binding.SoulBindable;
import com.enderio.enderio.api.soul.storage.SoulHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Soul binding for vanilla spawn eggs. The providers are registered for every {@link SpawnEggItem} once items are
 * registered (NeoForge: {@code platform.neoforge.NeoForgeCapabilities}).
 */
public class VanillaCompat {

    public static final BlockLookup.Provider<ItemStack, @Nullable Void, SoulBindable> SPAWN_EGG_BINDABLE_PROVIDER =
        (stack, v) -> new SpawnEggSoulBindable(stack);

    public static final BlockLookup.Provider<ItemStack, @Nullable Void, SoulHandler> SPAWN_EGG_HANDLER_PROVIDER =
        (stack, v) -> new SpawnEggSoulHandler(stack);

    /**
     * @return every registered spawn egg. Only valid after item registration.
     */
    public static List<Item> spawnEggs() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof SpawnEggItem).toList();
    }
}
