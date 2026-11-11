package com.enderio.core.platform.client;

import com.enderio.core.platform.Services;

/**
 * Client-only platform services. Kept apart from {@link Services} so a dedicated server never loads client classes.
 */
public final class ClientServices {
    public static final PlatformClient CLIENT = Services.load(PlatformClient.class);

    private ClientServices() {
    }
}
