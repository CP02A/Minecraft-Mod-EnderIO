package com.enderio.core.shim.neoforged.neoforge.registries;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.slf4j.Logger;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Fabric shim of NeoForge's {@code DeferredRegister}. Written for Ender IO against the public NeoForge API shape.
 * <p>
 * Entries are collected in order, exactly as on NeoForge. NeoForge registers them when the registry's
 * {@code RegisterEvent} fires ({@code register(IEventBus)}); Fabric has no such event, so the mod's Fabric entry
 * point calls {@link #register()}, which writes every entry to the built-in registry with
 * {@link Registry#register(Registry, ResourceKey, Object)} and binds the holders. Call it during mod initialization,
 * in vanilla registry order (blocks before items, ...), as NeoForge's event order would.
 * <p>
 * Custom registries ({@code makeRegistry}) and NeoForge's {@code RegisterEvent} are not part of the shim.
 */
public class DeferredRegister<T> {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final ResourceKey<? extends Registry<T>> registryKey;
    private final String namespace;
    private final Map<DeferredHolder<T, ? extends T>, Supplier<? extends T>> entries = new LinkedHashMap<>();
    private final Collection<DeferredHolder<T, ? extends T>> entriesView = Collections.unmodifiableSet(entries.keySet());
    private final Map<Identifier, Identifier> aliases = new LinkedHashMap<>();
    private boolean registered;

    public static <T> DeferredRegister<T> create(Registry<T> registry, String namespace) {
        return new DeferredRegister<>(registry.key(), namespace);
    }

    public static <T> DeferredRegister<T> create(ResourceKey<? extends Registry<T>> key, String namespace) {
        return new DeferredRegister<>(key, namespace);
    }

    public static <B> DeferredRegister<B> create(Identifier registryName, String namespace) {
        return new DeferredRegister<>(ResourceKey.createRegistryKey(registryName), namespace);
    }

    public static Items createItems(String namespace) {
        return new Items(namespace);
    }

    public static Blocks createBlocks(String namespace) {
        return new Blocks(namespace);
    }

    public static DataComponents createDataComponents(ResourceKey<Registry<DataComponentType<?>>> registryKey,
        String namespace) {
        return new DataComponents(registryKey, namespace);
    }

    protected DeferredRegister(ResourceKey<? extends Registry<T>> registryKey, String namespace) {
        this.registryKey = Objects.requireNonNull(registryKey);
        this.namespace = Objects.requireNonNull(namespace);
    }

    public <I extends T> DeferredHolder<T, I> register(String name, Supplier<? extends I> sup) {
        return register(name, key -> sup.get());
    }

    public <I extends T> DeferredHolder<T, I> register(String name, Function<Identifier, ? extends I> func) {
        if (registered) {
            throw new IllegalStateException("Cannot register new entries to DeferredRegister after it was registered");
        }

        Objects.requireNonNull(name);
        Objects.requireNonNull(func);
        Identifier key = Identifier.fromNamespaceAndPath(namespace, name);
        DeferredHolder<T, I> holder = createHolder(registryKey, key);
        if (entries.putIfAbsent(holder, () -> func.apply(key)) != null) {
            throw new IllegalArgumentException("Duplicate registration " + name);
        }

        return holder;
    }

    protected <I extends T> DeferredHolder<T, I> createHolder(ResourceKey<? extends Registry<T>> registryKey,
        Identifier key) {
        return DeferredHolder.create(registryKey, key);
    }

    public Supplier<Registry<T>> getRegistry() {
        return this::registry;
    }

    public TagKey<T> createTagKey(String path) {
        return createTagKey(Identifier.fromNamespaceAndPath(namespace, path));
    }

    public TagKey<T> createTagKey(Identifier location) {
        return TagKey.create(registryKey, location);
    }

    /**
     * Fabric registries have no aliases; the alias is only logged so missing-entry remaps are visible.
     */
    public void addAlias(Identifier from, Identifier to) {
        aliases.put(from, to);
    }

    /**
     * Fabric replacement for NeoForge's {@code register(IEventBus)}: registers every entry now, in order.
     *
     * @throws IllegalStateException if already registered or the registry does not exist.
     */
    public void register() {
        if (registered) {
            throw new IllegalStateException("DeferredRegister " + registryKey.identifier() + " (" + namespace
                + ") was already registered");
        }

        registered = true;
        Registry<T> registry = registry();
        for (var entry : entries.entrySet()) {
            T value = Objects.requireNonNull(entry.getValue().get(), () -> "Null value for " + entry.getKey());
            Registry.register(registry, entry.getKey().key(), value);
            entry.getKey().bind(true);
        }

        if (!aliases.isEmpty()) {
            LOGGER.debug("Ignoring {} registry aliases for {} on Fabric: {}", aliases.size(), registryKey.identifier(),
                aliases);
        }
    }

    /**
     * Only for shared code that still calls NeoForge's signature (the deprecated
     * {@code FluidDeferredRegister#register(IEventBus)}). {@code IEventBus} is a compile stub on Fabric, so this is
     * never reached; use {@link #register()}.
     */
    @Deprecated
    public void register(com.enderio.core.shim.neoforged.bus.api.IEventBus bus) {
        register();
    }

    public boolean isRegistered() {
        return registered;
    }

    public Collection<DeferredHolder<T, ? extends T>> getEntries() {
        return entriesView;
    }

    public ResourceKey<? extends Registry<T>> getRegistryKey() {
        return registryKey;
    }

    public Identifier getRegistryName() {
        return registryKey.identifier();
    }

    public String getNamespace() {
        return namespace;
    }

    @SuppressWarnings("unchecked")
    private Registry<T> registry() {
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.getValue(registryKey.identifier());
        if (registry == null) {
            throw new IllegalStateException("Registry " + registryKey.identifier() + " does not exist");
        }

        return registry;
    }

    /**
     * Shim of {@code DeferredRegister.Blocks}.
     */
    public static class Blocks extends DeferredRegister<Block> {
        protected Blocks(String namespace) {
            super(Registries.BLOCK, namespace);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <B extends Block> DeferredBlock<B> register(String name, Function<Identifier, ? extends B> func) {
            return (DeferredBlock<B>) super.register(name, func);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <B extends Block> DeferredBlock<B> register(String name, Supplier<? extends B> sup) {
            return (DeferredBlock<B>) super.register(name, sup);
        }

        public <B extends Block> DeferredBlock<B> registerBlock(String name,
            Function<BlockBehaviour.Properties, ? extends B> func, Supplier<BlockBehaviour.Properties> props) {
            return register(name, key -> func.apply(props.get().setId(ResourceKey.create(Registries.BLOCK, key))));
        }

        public <B extends Block> DeferredBlock<B> registerBlock(String name,
            Function<BlockBehaviour.Properties, ? extends B> func, UnaryOperator<BlockBehaviour.Properties> props) {
            return registerBlock(name, func, () -> props.apply(BlockBehaviour.Properties.of()));
        }

        public <B extends Block> DeferredBlock<B> registerBlock(String name,
            Function<BlockBehaviour.Properties, ? extends B> func) {
            return registerBlock(name, func, UnaryOperator.identity());
        }

        public DeferredBlock<Block> registerSimpleBlock(String name, Supplier<BlockBehaviour.Properties> props) {
            return registerBlock(name, Block::new, props);
        }

        public DeferredBlock<Block> registerSimpleBlock(String name, UnaryOperator<BlockBehaviour.Properties> props) {
            return registerBlock(name, Block::new, props);
        }

        public DeferredBlock<Block> registerSimpleBlock(String name) {
            return registerSimpleBlock(name, UnaryOperator.identity());
        }

        @Override
        protected <I extends Block> DeferredBlock<I> createHolder(ResourceKey<? extends Registry<Block>> registryKey,
            Identifier key) {
            return DeferredBlock.createBlock(ResourceKey.create(registryKey, key));
        }
    }

    /**
     * Shim of {@code DeferredRegister.Items}.
     */
    public static class Items extends DeferredRegister<Item> {
        protected Items(String namespace) {
            super(Registries.ITEM, namespace);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <I extends Item> DeferredItem<I> register(String name, Function<Identifier, ? extends I> func) {
            return (DeferredItem<I>) super.register(name, func);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <I extends Item> DeferredItem<I> register(String name, Supplier<? extends I> sup) {
            return (DeferredItem<I>) super.register(name, sup);
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(String name, Supplier<? extends Block> block,
            Supplier<Item.Properties> properties) {
            return registerItem(name, props -> new BlockItem(block.get(), props), properties);
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(String name, Supplier<? extends Block> block,
            UnaryOperator<Item.Properties> properties) {
            return registerSimpleBlockItem(name, block, () -> properties.apply(new Item.Properties()));
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(String name, Supplier<? extends Block> block) {
            return registerSimpleBlockItem(name, block, UnaryOperator.identity());
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(Holder<Block> block,
            Supplier<Item.Properties> properties) {
            return registerSimpleBlockItem(blockName(block), block::value, properties);
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(Holder<Block> block,
            UnaryOperator<Item.Properties> properties) {
            return registerSimpleBlockItem(blockName(block), block::value, properties);
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(Holder<Block> block) {
            return registerSimpleBlockItem(blockName(block), block::value);
        }

        private static String blockName(Holder<Block> block) {
            return block.unwrapKey().orElseThrow(() -> new IllegalArgumentException("Block holder has no key"))
                .identifier().getPath();
        }

        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> func,
            Supplier<Item.Properties> props) {
            return register(name, key -> func.apply(props.get().setId(ResourceKey.create(Registries.ITEM, key))));
        }

        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> func,
            UnaryOperator<Item.Properties> props) {
            return registerItem(name, func, () -> props.apply(new Item.Properties()));
        }

        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> func) {
            return registerItem(name, func, UnaryOperator.identity());
        }

        public DeferredItem<Item> registerSimpleItem(String name, Supplier<Item.Properties> props) {
            return registerItem(name, Item::new, props);
        }

        public DeferredItem<Item> registerSimpleItem(String name, UnaryOperator<Item.Properties> props) {
            return registerItem(name, Item::new, props);
        }

        public DeferredItem<Item> registerSimpleItem(String name) {
            return registerSimpleItem(name, UnaryOperator.identity());
        }

        @Override
        protected <I extends Item> DeferredItem<I> createHolder(ResourceKey<? extends Registry<Item>> registryKey,
            Identifier key) {
            return DeferredItem.createItem(ResourceKey.create(registryKey, key));
        }
    }

    /**
     * Shim of {@code DeferredRegister.DataComponents}.
     */
    public static class DataComponents extends DeferredRegister<DataComponentType<?>> {
        protected DataComponents(ResourceKey<Registry<DataComponentType<?>>> registryKey, String namespace) {
            super(registryKey, namespace);
        }

        public <D> DeferredHolder<DataComponentType<?>, DataComponentType<D>> registerComponentType(String name,
            UnaryOperator<DataComponentType.Builder<D>> builder) {
            return register(name, () -> builder.apply(DataComponentType.builder()).build());
        }
    }
}
