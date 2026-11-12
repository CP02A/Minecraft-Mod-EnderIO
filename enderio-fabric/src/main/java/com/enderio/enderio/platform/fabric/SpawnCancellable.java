package com.enderio.enderio.platform.fabric;

/**
 * Added to {@code Mob} by {@code MobMixin} (prefixed, isolation rule 4): whether an Ender IO spawn hook (aversion
 * obelisk) cancelled the spawn while the mob was finalized.
 */
public interface SpawnCancellable {
    boolean enderio$isSpawnCancelled();
}
