package com.enderio.core.common.registries;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;
import java.util.function.Supplier;

public class ItemDeferredRegister extends DeferredRegister.Items {

    public static ItemDeferredRegister create(String namespace) {
        return new ItemDeferredRegister(namespace);
    }

    protected ItemDeferredRegister(String namespace) {
        super(namespace);
    }

    public <T extends Item> Builder<T> builder(String name, Supplier<? extends T> factory) {
        return new Builder<>(name, factory);
    }

    public <T extends Item> Builder<T> builder(String name, Function<Item.Properties, ? extends T> factory) {
        return new Builder<>(name, () -> factory.apply(new Item.Properties().setId(itemKey(name))));
    }

    public <T extends Item> Builder<T> builder(String name, Function<Item.Properties, ? extends T> factory, Item.Properties properties) {
        return new Builder<>(name, () -> factory.apply(properties.setId(itemKey(name))));
    }

    /**
     * Items must know their registry key before construction, so pass it to {@link Item.Properties#setId}.
     */
    public ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(getNamespace(), name));
    }

    /**
     * The properties of a block's item, as vanilla's {@code Items.registerBlock} makes them: the block's description id,
     * and the block's required features, so an item whose block is behind a feature flag is behind it too (hidden
     * from the creative tabs, not craftable and not dropped while the flag is off).
     * NeoForge's {@code registerSimpleBlockItem} copies neither the features nor, on the Fabric shim, the prefix by
     * itself, so every Ender IO block item goes through here.
     */
    public static Item.Properties blockItemProperties(Block block, Item.Properties properties) {
        return properties.useBlockDescriptionPrefix().requiredFeatures(block.requiredFeatures());
    }

    @Override
    public DeferredItem<BlockItem> registerSimpleBlockItem(String name, Supplier<? extends Block> block,
        Supplier<Item.Properties> properties) {
        return registerItem(name, props -> new BlockItem(block.get(), props),
            () -> blockItemProperties(block.get(), properties.get()));
    }

    @Override
    protected <I extends Item> DeferredItem<I> createHolder(ResourceKey<? extends Registry<Item>> registryKey, Identifier key) {
        return ItemDeferredHolder.createItem(key);
    }

    public class Builder<T extends Item> {
        private final String name;
        private final Supplier<? extends T> factory;

        public Builder(String name, Supplier<? extends T> factory) {
            this.name = name;
            this.factory = factory;
        }

        // TODO: Capabilties

        public DeferredItem<T> build() {
            //noinspection unchecked
            var holder = (ItemDeferredHolder<T>)register(name, factory);
            return holder;
        }
    }
}
