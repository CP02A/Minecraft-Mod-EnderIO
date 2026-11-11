package com.enderio.core.common.blockentity;

import com.enderio.core.annotations.UseOnly;
import com.enderio.core.common.network.ClientboundDataSlotChange;
import com.enderio.core.common.network.NetworkDataSlot;
import com.enderio.core.common.network.ServerboundCDataSlotUpdate;
import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IFluidHandler;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.BlockLookupCache;
import com.enderio.core.common.util.LegacyDataFixer;
import com.enderio.core.platform.Services;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Base block entity class for EnderIO.
 * Handles data slot syncing and capability providers.
 */
public class EnderBlockEntity extends BlockEntity {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String DATA = "Data";
    public static final String INDEX = "Index";
    private final List<NetworkDataSlot<?>> dataSlots = new CopyOnWriteArrayList<>();
    private final List<Runnable> afterDataSync = new CopyOnWriteArrayList<>();

    private final Map<BlockCapability<?, ?>, EnumMap<Direction, BlockCapabilityCache<?, ?>>> selfCapabilities = new HashMap<>();
    private final Map<BlockCapability<?, ?>, EnumMap<Direction, BlockCapabilityCache<?, ?>>> neighbourCapabilities = new HashMap<>();

    private final Map<CacheFactory<?>, EnumMap<Direction, BlockLookupCache<?>>> selfCaches = new HashMap<>();
    private final Map<CacheFactory<?>, EnumMap<Direction, BlockLookupCache<?>>> neighbourCaches = new HashMap<>();

    public EnderBlockEntity(BlockEntityType<?> type, BlockPos worldPosition, BlockState blockState) {
        super(type, worldPosition, blockState);
    }

    // region Ticking

    @SuppressWarnings("unused")
    public static void tick(Level level, BlockPos pos, BlockState state, EnderBlockEntity blockEntity) {
        if (level.isClientSide()) {
            blockEntity.clientTick();
        } else {
            blockEntity.serverTick();
        }
        blockEntity.endTick();
    }

    private int nextTick = 0;

    /**
     * Perform server-side ticking
     */
    public void serverTick() {
        // Perform syncing.
        if (level != null) {
            if(nextTick-- == 0) { // do we really need to update it once a tick?
                sync();
                nextTick = 4;
            }
        }
    }

    /**
     * Perform client side ticking.
     */
    public void clientTick() {
    }

    /**
     * Perform client and server side ticking.
     */
    public void endTick() {
    }

    @UseOnly(LogicalSide.CLIENT)
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
    }

    // endregion

    // region Loader hooks

    // These methods have the same signatures as NeoForge's IBlockEntityExtension hooks, so on NeoForge they override
    // them and NeoForge calls them. They are declared here without @Override so shared code compiles on loaders that
    // have no such interface; there, the loader module calls them (Fabric: block entity load/unload events and Ender IO
    // mixins). Bodies match the NeoForge defaults. Always call super.

    /**
     * Called when this block entity is added to a loaded level, or right before its first tick when the chunk is
     * generated or loaded.
     */
    public void onLoad() {
        Services.BLOCK_ENTITIES.requestModelDataUpdate(this);
    }

    /**
     * Called when the chunk holding this block entity is unloaded.
     */
    public void onChunkUnloaded() {
    }

    /**
     * Called on the client with the data of a block entity update packet ({@link #getUpdatePacket()}).
     */
    public void onDataPacket(Connection connection, ValueInput input) {
        loadWithComponents(input);
    }

    // endregion

    // region Sync

    /**
     * This is the initial packet sent to a client loading the block (or when it is placed).
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag data = super.getUpdateTag(registries);

        ListTag dataList = new ListTag();
        for (int i = 0; i < dataSlots.size(); i++) {
            var slot = dataSlots.get(i);
            var nbt = slot.save(registries, true);

            CompoundTag slotTag = new CompoundTag();
            slotTag.putInt(INDEX, i);
            slotTag.put(DATA, nbt);

            dataList.add(slotTag);
        }

        data.put(DATA, dataList);

        // NEW: Add synced data properties.
        saveAdditionalSynced(data, registries);

        // Mark the data as current so the client does not try to upgrade it (see loadAdditional).
        LegacyDataFixer.stampVersion(data);

        return data;
    }

    /**
     * This is the client handling the tag above.
     * Loader hook like {@link #onLoad()} (NeoForge: {@code IBlockEntityExtension#handleUpdateTag}).
     * @param input The data sent from {@link BlockEntity#getUpdateTag(HolderLookup.Provider)}
     */
    public void handleUpdateTag(ValueInput input) {
        // Same as the NeoForge default.
        loadWithComponents(input);
        HolderLookup.Provider lookupProvider = input.lookup();

        if (input.read(DATA, ExtraCodecs.NBT).orElse(null) instanceof ListTag dataList) {
            for (Tag dataEntry : dataList) {
                if (dataEntry instanceof CompoundTag slotData) {
                    int slotIdx = slotData.getIntOr(INDEX, -1);
                    if (slotIdx < 0 || slotIdx >= dataSlots.size()) {
                        continue;
                    }

                    dataSlots.get(slotIdx).parse(lookupProvider, Objects.requireNonNull(slotData.get(DATA)));
                }
            }

            for (Runnable task : afterDataSync) {
                task.run();
            }
        }
    }

    private byte @Nullable [] createBufferSlotUpdate() {
        List<Integer> needsUpdate = new ArrayList<>();
        for (int i = 0; i < dataSlots.size(); i++) {
            if (dataSlots.get(i).doesNeedUpdate()) {
                needsUpdate.add(i);
            }
        }

        if (needsUpdate.isEmpty()) {
            return null;
        }

        // Fine to use a normal byte buf here, we're not using codecs in here.
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try{
            buf.writeInt(needsUpdate.size());
            needsUpdate.forEach(i -> {
                buf.writeInt(i);
                dataSlots.get(i).write(buf);
            });
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return data;
        }finally {
            buf.release(); // release the buffer safely
        }
    }

    @Deprecated(forRemoval = true, since = "7.1")
    public <T extends NetworkDataSlot<?>> T addDataSlot(T slot) {
        dataSlots.add(slot);
        return slot;
    }

    @Deprecated(forRemoval = true, since = "7.1")
    public void addAfterSyncRunnable(Runnable runnable) {
        afterDataSync.add(runnable);
    }

    /**
     * Fire this when you change the value of a {@link NetworkDataSlot} on the client side.
     */
    @Deprecated(forRemoval = true, since = "7.1")
    public <T> void clientUpdateSlot(@Nullable NetworkDataSlot<T> slot, T value) {
        if (slot == null) {
            return;
        }

        if (dataSlots.contains(slot)) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try{
                buf.writeInt(dataSlots.indexOf(slot));
                slot.write(buf, value);
                byte[] data = new byte[buf.readableBytes()];
                buf.readBytes(data);
                ClientPacketDistributor.sendToServer(new ClientboundDataSlotChange(getBlockPos(), data));
            }finally {
                buf.release(); // release the buffer safely
            }
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_NEIGHBORS);
        }
    }

    /**
     * Sync the BlockEntity to all tracking players. Don't call this if you don't know what you do
     */
    @Deprecated(forRemoval = true, since = "7.1")
    @UseOnly(LogicalSide.SERVER)
    public void sync() {
        var syncData = createBufferSlotUpdate();
        if (syncData != null && level instanceof ServerLevel serverLevel) {
            setChanged();
            PacketDistributor.sendToPlayersTrackingChunk(serverLevel, ChunkPos.containing(getBlockPos()),
                    new ServerboundCDataSlotUpdate(getBlockPos(), syncData));
        }
    }

    @Deprecated(forRemoval = true, since = "7.1")
    public void clientHandleBufferSync(RegistryFriendlyByteBuf buf) {
        for (int amount = buf.readInt(); amount > 0; amount--) {
            int index = buf.readInt();
            dataSlots.get(index).read(buf);
        }

        for (Runnable task : afterDataSync) {
            task.run();
        }
    }

    @Deprecated(forRemoval = true, since = "7.1")
    public void serverHandleBufferChange(RegistryFriendlyByteBuf buf) {
        int index;
        try {
            index = buf.readInt();
        } catch (Exception e) {
            throw new IllegalStateException("Invalid buffer was passed over the network to the server.");
        }

        dataSlots.get(index).read(buf);
    }

    // New Sync

    // region Legacy NBT bridge

    // TODO(26.3): Block entities now save through ValueOutput/ValueInput. These overloads keep Ender IO's existing
    //  CompoundTag-based save code working by bridging to the new API. Migrate subclasses to ValueIO over time.

    @Override
    protected final void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = registriesForSaving();
        saveAdditional(tag, registries);
        if (!tag.isEmpty()) {
            LegacyDataFixer.stampVersion(tag);
        }
        // Same as NeoForge's ValueOutput#store(CompoundTag), which other loaders lack.
        for (var entry : tag.entrySet()) {
            output.store(entry.getKey(), ExtraCodecs.NBT, entry.getValue());
        }
    }

    @Override
    protected final void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loadAdditional(upgradeLegacyData(readAsTag(input)), input.lookup());
    }

    // Keys at the root of a block entity tag that belong to vanilla/NeoForge, not to us.
    // "neoforge:attachments" is NeoForge's AttachmentHolder.ATTACHMENTS_NBT_KEY, spelled out so shared code does not
    // reference NeoForge (checkSharedSources). On other loaders the key is simply absent.
    private static final Set<String> VANILLA_ROOT_KEYS = Set.of("id", "x", "y", "z", "components",
        "neoforge:attachments");

    /**
     * Vanilla's DataFixer does not know Ender IO block entities, so item stacks in our NBT (inventories, filters,
     * facades) keep the format of the Minecraft version that saved them. Upgrade them here. Data without a
     * {@link LegacyDataFixer#DATA_VERSION_KEY} stamp was written by Ender IO on 1.21.1.
     * The stamp is left in the tag so subclasses can upgrade other values with {@link LegacyDataFixer#readVersion}.
     */
    private static CompoundTag upgradeLegacyData(CompoundTag tag) {
        return LegacyDataFixer.fixNestedItemStacks(tag, LegacyDataFixer.readVersion(tag), VANILLA_ROOT_KEYS);
    }

    /**
     * Read the whole content of a {@link ValueInput} as a {@link CompoundTag}, for code that still works with NBT.
     */
    protected static CompoundTag readAsTag(ValueInput input) {
        return input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
    }

    /**
     * Write this block entity's data. Always call super.
     */
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        saveAdditionalSynced(tag, registries);
    }

    /**
     * Read this block entity's data. Always call super.
     */
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
    }

    /**
     * ValueOutput does not expose its registries, so saving uses the level's registries where possible.
     */
    private HolderLookup.Provider registriesForSaving() {
        if (level != null) {
            return level.registryAccess();
        }

        var server = Services.PLATFORM.currentServer();
        if (server != null) {
            return server.registryAccess();
        }

        throw new IllegalStateException("Cannot save block entity " + this + " without registry access");
    }

    // endregion

    /**
     * Override this to write data which should be synced over the network.
     * Must be opted-in by overriding {@link BlockEntity#getUpdatePacket}.
     */
    protected void saveAdditionalSynced(CompoundTag tag, HolderLookup.Provider registries) {
    }

    // endregion

    // region Neighbouring transfer handlers

    /**
     * @return this block's own item handler on {@code side} (as other blocks see it), cached; null on the client.
     */
    @Nullable
    protected IItemHandler getSelfItems(Direction side) {
        return getSelfCached(ITEMS, side);
    }

    /**
     * @return the item handler of the neighbour on {@code side}, facing this block, cached; null on the client.
     */
    @Nullable
    protected IItemHandler getNeighbouringItems(Direction side) {
        return getNeighbourCached(ITEMS, side);
    }

    @Nullable
    protected IFluidHandler getSelfFluids(Direction side) {
        return getSelfCached(FLUIDS, side);
    }

    @Nullable
    protected IFluidHandler getNeighbouringFluids(Direction side) {
        return getNeighbourCached(FLUIDS, side);
    }

    @Nullable
    protected IEnergyStorage getSelfEnergy(Direction side) {
        return getSelfCached(ENERGY, side);
    }

    @Nullable
    protected IEnergyStorage getNeighbouringEnergy(Direction side) {
        return getNeighbourCached(ENERGY, side);
    }

    @FunctionalInterface
    private interface CacheFactory<T> {
        BlockLookupCache<T> create(ServerLevel level, BlockPos pos, Direction side);
    }

    private static final CacheFactory<IItemHandler> ITEMS = (level, pos, side) -> Services.TRANSFER.cacheItems(level, pos, side);
    private static final CacheFactory<IFluidHandler> FLUIDS = (level, pos, side) -> Services.TRANSFER.cacheFluids(level, pos, side);
    private static final CacheFactory<IEnergyStorage> ENERGY = (level, pos, side) -> Services.TRANSFER.cacheEnergy(level, pos, side);

    @Nullable
    private <T> T getSelfCached(CacheFactory<T> factory, Direction side) {
        if (level == null) {
            return null;
        }

        var caches = selfCaches.get(factory);
        if (caches == null) {
            // First request for this kind of handler: create the caches for all sides.
            caches = new EnumMap<>(Direction.class);
            selfCaches.put(factory, caches);
            if (level instanceof ServerLevel serverLevel) {
                for (Direction direction : Direction.values()) {
                    caches.put(direction, factory.create(serverLevel, getBlockPos(), direction));
                }
            }
        }

        var cache = caches.get(side);
        // noinspection unchecked
        return cache != null ? (T) cache.get() : null;
    }

    @Nullable
    private <T> T getNeighbourCached(CacheFactory<T> factory, Direction side) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }

        var caches = neighbourCaches.computeIfAbsent(factory, f -> new EnumMap<>(Direction.class));
        var cache = caches.computeIfAbsent(side,
            s -> factory.create(serverLevel, getBlockPos().relative(s), s.getOpposite()));

        // noinspection unchecked
        return (T) cache.get();
    }

    // endregion

    // region Neighboring Capabilities (deprecated, NeoForge only)

    // TODO: NEO-PORT: We might want handling for Void contexts.
    // However cannot have two methods with same method name and different context
    // type params :(

    /**
     * @deprecated NeoForge-only. Use {@link #getSelfItems}, {@link #getSelfFluids} or {@link #getSelfEnergy}.
     */
    @Deprecated
    @Nullable
    protected <T> T getSelfCapability(BlockCapability<T, Direction> capability, Direction side) {
        if (level == null) {
            return null;
        }

        if (!selfCapabilities.containsKey(capability)) {
            // We've not seen this capability before, time to register it!
            selfCapabilities.put(capability, new EnumMap<>(Direction.class));

            for (Direction direction : Direction.values()) {
                populateSelfCachesFor(direction, capability);
            }
        }

        if (!selfCapabilities.get(capability).containsKey(side)) {
            return null;
        }

        // noinspection unchecked
        return (T) selfCapabilities.get(capability).get(side).getCapability();
    }

    private void populateSelfCachesFor(Direction direction, BlockCapability<?, Direction> capability) {
        if (level instanceof ServerLevel serverLevel) {
            selfCapabilities.get(capability)
                    .put(direction, BlockCapabilityCache.create(capability, serverLevel, getBlockPos(), direction));
        }
    }

    /**
     * @deprecated NeoForge-only. Use {@link #getNeighbouringItems}, {@link #getNeighbouringFluids} or
     *             {@link #getNeighbouringEnergy}.
     */
    // TODO: Ensure SERVER usage sometime.
    @Deprecated
    @Nullable
    protected <T> T getNeighbouringCapability(BlockCapability<T, Direction> capability, Direction side) {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }

        var sidedCaches = neighbourCapabilities.computeIfAbsent(capability, c -> new EnumMap<>(Direction.class));
        var cache = sidedCaches.computeIfAbsent(side,
                s -> BlockCapabilityCache.create(capability, serverLevel, getBlockPos().relative(s), s.getOpposite()));

        // noinspection unchecked
        return (T) cache.getCapability();
    }

    // endregion
}
