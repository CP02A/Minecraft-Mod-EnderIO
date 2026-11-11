package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.init.EIOCreativeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * NeoForge event subscribers for shared code. Each listener only adapts the NeoForge event to a shared hook method,
 * so the Fabric project can call the same hooks from Fabric API callbacks or Ender IO mixins.
 */
public final class NeoForgeEnderIOEvents {
    private NeoForgeEnderIOEvents() {
    }

    static void register(IEventBus modEventBus) {
        IEventBus gameBus = NeoForge.EVENT_BUS;

        NeoForgeCapabilities.register(modEventBus);

        modEventBus.addListener(BuildCreativeModeTabContentsEvent.class,
            event -> EIOCreativeTabs.addToExistingTabs(event.getTabKey(), event));
    }
}
