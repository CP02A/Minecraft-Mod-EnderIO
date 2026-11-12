package com.enderio.enderio.compat.cctweaked;

/**
 * enderio-fabric stand-in for the CC: Tweaked integration (excluded until phase 10; CC: Tweaked has a Fabric build).
 * {@code EnderIO.init} calls it when CC: Tweaked is loaded; on Fabric it does nothing yet.
 */
public final class ComputerCraftCompat {
    private ComputerCraftCompat() {
    }

    public static void init() {
        // TODO(fabric, phase 10): register the bundled redstone provider through CC: Tweaked's Fabric API.
    }
}
