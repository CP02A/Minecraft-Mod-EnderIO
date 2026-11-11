package com.enderio.core.platform.neoforge;

import com.enderio.core.EnderCore;
import net.neoforged.fml.common.Mod;

/**
 * endercore's NeoForge entry point. Shared construction work is in {@link EnderCore#init()}.
 */
@Mod(EnderCore.MOD_ID)
public final class NeoForgeEnderCore {
    public NeoForgeEnderCore() {
        EnderCore.init();
    }
}
