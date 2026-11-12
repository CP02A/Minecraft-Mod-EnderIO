package com.enderio.enderio.fabric.gametest;

import com.enderio.core.common.transfer.IEnergyStorage;
import com.enderio.core.common.transfer.IItemHandler;
import com.enderio.core.platform.Services;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.io.IOConfigurable;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.foundation.io.energy.IMachineEnergyStorage;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Loader-neutral version of Ender IO's {@code EnderGameTestHelper}/{@code ConduitGameTestHelper} for the Fabric game
 * tests: the same methods and the same coordinate convention (relative y = 1 is the bottom layer, as before 26.x), but
 * the handlers come from {@code Services.TRANSFER} instead of NeoForge capabilities, so the tests run on both loaders
 * once the shared game tests move to it. Wraps the vanilla {@link GameTestHelper} Fabric passes to a test.
 */
public final class EnderTestHelper {
    private static final UUID FAKE_PLAYER_UUID = UUID.fromString("dc8dcc7b-033e-4157-a547-26cae4971aba");

    private final GameTestHelper helper;
    private Player fakePlayer;

    public EnderTestHelper(GameTestHelper helper) {
        this.helper = helper;
    }

    public GameTestHelper vanilla() {
        return helper;
    }

    public ServerLevel getLevel() {
        return helper.getLevel();
    }

    public GameTestSequence startSequence() {
        return helper.startSequence();
    }

    // region Coordinates and blocks

    /** Absolute position of a test position in the legacy convention (y = 1 is the bottom layer). */
    public BlockPos absolutePos(int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y - 1, z));
    }

    public void setBlock(int x, int y, int z, Block block) {
        setBlock(x, y, z, block.defaultBlockState());
    }

    public void setBlock(int x, int y, int z, BlockState state) {
        helper.setBlock(new BlockPos(x, y - 1, z), state);
    }

    public void destroyBlock(int x, int y, int z) {
        helper.destroyBlock(new BlockPos(x, y - 1, z));
    }

    public void changeIoConfig(int x, int y, int z, Consumer<IOConfigurable> configurer) {
        if (getLevel().getBlockEntity(absolutePos(x, y, z)) instanceof IOConfigurable configurable) {
            configurer.accept(configurable);
        } else {
            throw fail("No IOConfigurable at " + x + "," + y + "," + z);
        }
    }

    public RuntimeException fail(String message) {
        return helper.assertionException(message);
    }

    // endregion

    // region Items

    private IItemHandler items(int x, int y, int z) {
        IItemHandler handler = Services.TRANSFER.findItems(getLevel(), absolutePos(x, y, z), null);
        if (handler == null) {
            throw fail("No item handler at " + x + "," + y + "," + z);
        }

        return handler;
    }

    public void insertIntoContainer(int x, int y, int z, Item item, int count) {
        insertIntoContainer(x, y, z, new ItemStack(item, count));
    }

    public void insertIntoContainer(int x, int y, int z, ItemStack stack) {
        IItemHandler handler = items(x, y, z);
        int count = stack.getCount();
        for (int i = 0; i < handler.getSlots() && count > 0; i++) {
            int toInsert = Math.min(count, handler.getSlotLimit(i));
            ItemStack remainder = handler.insertItem(i, stack.copyWithCount(toInsert), false);
            count -= toInsert - remainder.getCount();
        }

        if (count > 0) {
            throw fail("Could not insert " + stack.getCount() + " " + stack.getItem() + " at " + x + "," + y + "," + z);
        }
    }

    public int countInContainer(int x, int y, int z, Item item) {
        IItemHandler handler = items(x, y, z);
        int found = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }

        return found;
    }

    public void assertContainerHasExactly(int x, int y, int z, Item item, int count) {
        int found = countInContainer(x, y, z, item);
        if (found != count) {
            throw fail("Expected " + count + " of " + item + " at " + x + "," + y + "," + z + " but found " + found);
        }
    }

    // endregion

    // region Energy

    private IEnergyStorage energy(int x, int y, int z) {
        IEnergyStorage storage = Services.TRANSFER.findEnergy(getLevel(), absolutePos(x, y, z), null);
        if (storage == null) {
            throw fail("No energy handler at " + x + "," + y + "," + z);
        }

        return storage;
    }

    public void provideEnergyExact(int x, int y, int z, int amount) {
        IEnergyStorage storage = energy(x, y, z);
        IEnergyStorage unwrapped = Services.TRANSFER.unwrapEnergy(storage);
        int inserted = unwrapped instanceof IMachineEnergyStorage machine
            ? machine.addEnergy(amount)
            : storage.receiveEnergy(amount, false);
        if (inserted != amount) {
            throw fail("Could only insert " + inserted + " of " + amount + " energy at " + x + "," + y + "," + z);
        }
    }

    public void provideEnergy(int x, int y, int z, int amount) {
        IEnergyStorage storage = energy(x, y, z);
        if (Services.TRANSFER.unwrapEnergy(storage) instanceof IMachineEnergyStorage machine) {
            machine.addEnergy(amount);
        } else {
            storage.receiveEnergy(amount, false);
        }
    }

    public int getEnergyStored(int x, int y, int z) {
        return energy(x, y, z).getEnergyStored();
    }

    public void assertEnergyStored(int x, int y, int z, int expected) {
        int stored = getEnergyStored(x, y, z);
        if (stored != expected) {
            throw fail("Expected " + expected + " energy at " + x + "," + y + "," + z + " but found " + stored);
        }
    }

    // endregion

    // region Conduits

    public Holder<Conduit<?, ?>> getConduit(ResourceKey<Conduit<?, ?>> key) {
        return getLevel().registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(key);
    }

    public Player getPlayer() {
        if (fakePlayer == null) {
            fakePlayer = Services.GAMEPLAY.createFakePlayer(getLevel(), new GameProfile(FAKE_PLAYER_UUID, "[EnderIO]"));
        }

        return fakePlayer;
    }

    public void placeConduit(Holder<Conduit<?, ?>> conduit, int x, int y, int z) {
        BlockPos pos = absolutePos(x, y, z);
        ItemStack stack = ConduitBlockItem.getStackFor(conduit, 1);
        if (stack.getItem() instanceof BlockItem blockItem) {
            blockItem.place(new BlockPlaceContext(getLevel(), getPlayer(), InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false)));
        }
    }

    public ConduitBundleBlockEntity getConduitBundle(int x, int y, int z) {
        if (getLevel().getBlockEntity(absolutePos(x, y, z)) instanceof ConduitBundleBlockEntity bundle) {
            return bundle;
        }

        throw fail("No conduit bundle at " + x + "," + y + "," + z);
    }

    // endregion
}
