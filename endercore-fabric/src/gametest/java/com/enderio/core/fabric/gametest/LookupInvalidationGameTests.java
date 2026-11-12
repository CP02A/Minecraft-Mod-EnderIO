package com.enderio.core.fabric.gametest;

import com.enderio.core.platform.BlockLookupCache;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.fabric.FabricLookupInvalidation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cached block lookups notify their invalidation listeners like NeoForge's {@code BlockCapabilityCache}: on
 * {@code Services.LOOKUPS.invalidate}, on block entity placement/removal, only after a query, and not once invalid.
 */
public class LookupInvalidationGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    @GameTest
    public void invalidateNotifiesListeners(GameTestHelper helper) {
        helper.setBlock(POS, EnderCoreGameTestMod.MACHINE_BLOCK.get());
        var level = helper.getLevel();
        var absolute = helper.absolutePos(POS);
        var calls = new AtomicInteger();
        BlockLookupCache<?> cache = Services.TRANSFER.cacheEnergy(level, absolute, Direction.UP, () -> true,
            calls::incrementAndGet);

        // Not queried yet: no notification (as on NeoForge).
        Services.LOOKUPS.invalidate(level, absolute);
        helper.assertValueEqual(calls.get(), 0, "notifications before the first query");

        helper.assertTrue(cache.get() != null, "energy storage found");
        Services.LOOKUPS.invalidate(level, absolute);
        helper.assertValueEqual(calls.get(), 1, "notifications after invalidate");

        // Notified once per query.
        Services.LOOKUPS.invalidate(level, absolute);
        helper.assertValueEqual(calls.get(), 1, "notifications without a new query");
        helper.succeed();
    }

    @GameTest
    public void blockEntityChangesNotifyListeners(GameTestHelper helper) {
        var level = helper.getLevel();
        var absolute = helper.absolutePos(POS);
        var calls = new AtomicInteger();
        BlockLookupCache<?> cache = Services.TRANSFER.cacheEnergy(level, absolute, Direction.UP, () -> true,
            calls::incrementAndGet);

        helper.assertTrue(cache.get() == null, "nothing exposed yet");
        helper.setBlock(POS, EnderCoreGameTestMod.MACHINE_BLOCK.get());
        helper.assertTrue(calls.get() >= 1, "placing a block entity notifies");
        helper.assertTrue(cache.get() != null, "energy storage found after placement");

        int before = calls.get();
        helper.setBlock(POS, Blocks.AIR);
        helper.assertTrue(calls.get() > before, "removing a block entity notifies");
        helper.assertTrue(cache.get() == null, "nothing exposed after removal");
        helper.succeed();
    }

    @GameTest
    public void invalidListenersAreDropped(GameTestHelper helper) {
        helper.setBlock(POS, EnderCoreGameTestMod.MACHINE_BLOCK.get());
        var level = helper.getLevel();
        var absolute = helper.absolutePos(POS);
        var calls = new AtomicInteger();
        var valid = new AtomicBoolean(true);
        BlockLookupCache<?> cache = Services.TRANSFER.cacheItems(level, absolute, Direction.UP, valid::get,
            calls::incrementAndGet);
        int registered = FabricLookupInvalidation.listenerCount(level, absolute);
        helper.assertTrue(registered >= 1, "listener registered");

        cache.get();
        valid.set(false);
        Services.LOOKUPS.invalidate(level, absolute);
        helper.assertValueEqual(calls.get(), 0, "notifications once invalid");
        helper.assertValueEqual(FabricLookupInvalidation.listenerCount(level, absolute), registered - 1,
            "listeners after invalidating an invalid one");
        helper.succeed();
    }
}
