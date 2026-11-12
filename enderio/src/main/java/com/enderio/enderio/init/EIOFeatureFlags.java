package com.enderio.enderio.init;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.platform.EnderIOServices;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlag;

public class EIOFeatureFlags {
    public static final FeatureFlag ENDERFACE = EnderIOServices.EXTENSIONS
        .customFeatureFlag(Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, "enderface"));

    public static final FeatureFlag NIARD = EnderIOServices.EXTENSIONS
        .customFeatureFlag(Identifier.fromNamespaceAndPath(EnderIO.MOD_ID, "niard"));
}
