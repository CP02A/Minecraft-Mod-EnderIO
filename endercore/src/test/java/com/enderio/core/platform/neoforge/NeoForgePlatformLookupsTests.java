package com.enderio.core.platform.neoforge;

import com.enderio.core.EnderCore;
import com.enderio.core.platform.Services;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class NeoForgePlatformLookupsTests {
    private interface TestApi {
    }

    private static MinecraftServer server;

    @BeforeAll
    public static void startServer() {
        server = EphemeralTestServerProvider.grabServer();
    }

    /**
     * Ender IO declares its capabilities directly with {@code BlockCapability.create*}; lookups made through the
     * service must be the very same capabilities so both paths see the same providers.
     */
    @Test
    public void lookupsAreTheInternedNeoForgeCapabilities() {
        var id = EnderCore.loc("test_api");

        var sided = (NeoForgeBlockLookup<TestApi, Direction>) Services.LOOKUPS.sidedBlock(id, TestApi.class);
        assertSame(BlockCapability.createSided(id, TestApi.class), sided.capability());
        assertEquals(id, sided.id());
        assertEquals(TestApi.class, sided.type());

        // Capability ids are unique per kind, so the unsided lookup needs its own id.
        var unsidedId = EnderCore.loc("test_api_unsided");
        var unsided = (NeoForgeBlockLookup<TestApi, Void>) Services.LOOKUPS.block(unsidedId, TestApi.class);
        assertSame(BlockCapability.createVoid(unsidedId, TestApi.class), unsided.capability());

        var item = (NeoForgeItemLookup<TestApi, Void>) Services.LOOKUPS.item(id, TestApi.class);
        assertSame(ItemCapability.createVoid(id, TestApi.class), item.capability());

        assertEquals(Services.LOOKUPS.sidedBlock(id, TestApi.class), sided);
    }

    @Test
    public void itemLookupsWithoutProvidersFindNothing() {
        var lookup = Services.LOOKUPS.item(EnderCore.loc("test_api"), TestApi.class);
        assertNull(lookup.find(new ItemStack(Items.STONE), null));
        assertNull(lookup.find(ItemStack.EMPTY, null));
    }

    @Test
    public void currentServerIsTheRunningServer() {
        assertSame(server, Services.PLATFORM.currentServer());
    }
}
