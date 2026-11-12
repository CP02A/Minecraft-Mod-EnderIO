package com.enderio.core.platform;

import com.enderio.core.EnderCore;
import com.enderio.core.platform.neoforge.NeoForgePlatformAttachments;
import com.enderio.core.platform.neoforge.NeoForgePlatformBlockEntities;
import com.enderio.core.platform.neoforge.NeoForgePlatformConfig;
import com.enderio.core.platform.neoforge.NeoForgePlatformEvents;
import com.enderio.core.platform.neoforge.NeoForgePlatformFluids;
import com.enderio.core.platform.neoforge.NeoForgePlatformInfo;
import com.enderio.core.platform.neoforge.NeoForgePlatformLookups;
import com.enderio.core.platform.neoforge.NeoForgePlatformMenus;
import com.enderio.core.platform.neoforge.NeoForgePlatformNetworking;
import com.enderio.core.platform.neoforge.NeoForgePlatformTransfer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ServicesTests {

    @Test
    public void selectReturnsTheOnlyProvider() {
        var provider = new Object();
        assertSame(provider, Services.select(Object.class, List.of(provider)));
    }

    @Test
    public void selectFailsWithoutProvider() {
        var e = assertThrows(IllegalStateException.class, () -> Services.select(Runnable.class, List.of()));
        assertTrue(e.getMessage().contains("META-INF/services/java.lang.Runnable"), e.getMessage());
    }

    @Test
    public void selectFailsWithTwoProviders() {
        Runnable a = () -> { };
        Runnable b = () -> { };
        var e = assertThrows(IllegalStateException.class, () -> Services.select(Runnable.class, List.of(a, b)));
        assertTrue(e.getMessage().startsWith("More than one implementation"), e.getMessage());
    }

    /**
     * The real {@code ServiceLoader} lookup inside the FML module layer finds the NeoForge implementations listed in
     * endercore's {@code META-INF/services}.
     */
    @Test
    public void neoForgeImplementationsAreLoaded() {
        assertTrue(Services.PLATFORM instanceof NeoForgePlatformInfo);
        assertTrue(Services.EVENTS instanceof NeoForgePlatformEvents);
        assertTrue(Services.TRANSFER instanceof NeoForgePlatformTransfer);
        assertTrue(Services.MENUS instanceof NeoForgePlatformMenus);
        assertTrue(Services.ATTACHMENTS instanceof NeoForgePlatformAttachments);
        assertTrue(Services.NETWORKING instanceof NeoForgePlatformNetworking);
        assertTrue(Services.CONFIG instanceof NeoForgePlatformConfig);
        assertTrue(Services.LOOKUPS instanceof NeoForgePlatformLookups);
        assertTrue(Services.BLOCK_ENTITIES instanceof NeoForgePlatformBlockEntities);
        assertTrue(Services.FLUIDS instanceof NeoForgePlatformFluids);
    }

    /**
     * Mod loading is over when tests run, so endercore's mod-bus hooks have already replayed the queues. A late
     * registration must fail instead of being silently dropped; this also shows the hooks were subscribed.
     */
    @Test
    public void registrationsAfterModLoadingAreRejected() {
        assertThrows(IllegalStateException.class, () -> Services.ATTACHMENTS
            .register(AttachmentSpec.builder(EnderCore.loc("late"), () -> 0).build()));
        assertThrows(IllegalStateException.class, () -> Services.NETWORKING.register(PayloadRegistrations.create("1")));
        assertThrows(IllegalStateException.class, () -> Services.EVENTS.onCommonSetup(() -> { }));
        assertThrows(IllegalStateException.class, () -> Services.TRANSFER.exposeItemEnergy(() -> null, stack -> 0, List.of()));
        assertThrows(IllegalStateException.class, () -> Services.TRANSFER.exposeItemFluids(() -> null, stack -> 0,
            fluid -> true, List.of()));
        assertThrows(IllegalStateException.class, () -> Services.LOOKUPS.item(EnderCore.loc("late"), Runnable.class)
            .registerItems((stack, context) -> null, List.of()));
    }

    @Test
    public void platformInfoSeesTheTestedMod() {
        assertEquals("neoforge", Services.PLATFORM.loaderName());
        assertTrue(Services.PLATFORM.isModLoaded(EnderCore.MOD_ID));
        assertTrue(Services.PLATFORM.modVersion(EnderCore.MOD_ID).isPresent());
        assertTrue(Services.PLATFORM.modVersion("enderio_no_such_mod").isEmpty());
        assertTrue(Services.PLATFORM.configDirectory().startsWith(Services.PLATFORM.gameDirectory()));
    }
}
