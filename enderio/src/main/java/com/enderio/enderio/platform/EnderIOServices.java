package com.enderio.enderio.platform;

import com.enderio.core.platform.Services;

/**
 * enderio's own platform services, loaded like endercore's ({@link Services#load}); each loader jar lists its
 * implementation in {@code META-INF/services/<interface name>}.
 */
public final class EnderIOServices {
    public static final PlatformExtensions EXTENSIONS = Services.load(PlatformExtensions.class);

    private EnderIOServices() {
    }
}
