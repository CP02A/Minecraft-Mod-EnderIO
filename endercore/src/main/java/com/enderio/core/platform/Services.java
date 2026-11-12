package com.enderio.core.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Collectors;

/**
 * Loads the loader-specific implementation of each platform service with {@link ServiceLoader}.
 * <p>
 * Every service interface in {@code com.enderio.core.platform} has exactly one implementation per loader, listed in
 * {@code META-INF/services/<interface name>} of that loader's jar. The NeoForge implementations live in
 * {@code com.enderio.core.platform.neoforge}; the Fabric ones will live in the endercore Fabric project.
 * <p>
 * Shared code uses the constants below. Client-only services are in
 * {@link com.enderio.core.platform.client.ClientServices}, so a dedicated server never loads them.
 */
public final class Services {
    public static final PlatformInfo PLATFORM = load(PlatformInfo.class);
    public static final PlatformEvents EVENTS = load(PlatformEvents.class);
    public static final PlatformTransfer TRANSFER = load(PlatformTransfer.class);
    public static final PlatformMenus MENUS = load(PlatformMenus.class);
    public static final PlatformAttachments ATTACHMENTS = load(PlatformAttachments.class);
    public static final PlatformNetworking NETWORKING = load(PlatformNetworking.class);
    public static final PlatformConfig CONFIG = load(PlatformConfig.class);
    public static final PlatformLookups LOOKUPS = load(PlatformLookups.class);
    public static final PlatformBlockEntities BLOCK_ENTITIES = load(PlatformBlockEntities.class);
    public static final PlatformDataMaps DATA_MAPS = load(PlatformDataMaps.class);
    public static final PlatformGameplay GAMEPLAY = load(PlatformGameplay.class);
    public static final PlatformRegistries REGISTRIES = load(PlatformRegistries.class);
    public static final PlatformFluids FLUIDS = load(PlatformFluids.class);
    public static final PlatformIngredients INGREDIENTS = load(PlatformIngredients.class);

    private Services() {
    }

    /**
     * Loads the single implementation of {@code type}.
     *
     * @throws IllegalStateException if there is no implementation or more than one.
     */
    public static <T> T load(Class<T> type) {
        List<T> providers = new ArrayList<>();
        ServiceLoader.load(type, Services.class.getClassLoader()).forEach(providers::add);
        return select(type, providers);
    }

    /**
     * Picks the only provider. Separate from {@link #load(Class)} so the error handling can be unit tested.
     */
    static <T> T select(Class<T> type, List<? extends T> providers) {
        if (providers.isEmpty()) {
            throw new IllegalStateException("No implementation of platform service " + type.getName()
                + " found. The loader module must list one in META-INF/services/" + type.getName());
        }

        if (providers.size() > 1) {
            throw new IllegalStateException("More than one implementation of platform service " + type.getName()
                + ": " + providers.stream().map(p -> p.getClass().getName()).collect(Collectors.joining(", ")));
        }

        return providers.getFirst();
    }
}
