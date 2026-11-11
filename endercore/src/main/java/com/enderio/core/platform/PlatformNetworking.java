package com.enderio.core.platform;

/**
 * Registers network payloads.
 * <p>
 * NeoForge: {@code RegisterPayloadHandlersEvent} + {@code PayloadRegistrar}. Fabric: {@code PayloadTypeRegistry}
 * plus {@code ServerPlayNetworking} receivers in the mod initializer and {@code ClientPlayNetworking} receivers in the
 * client initializer.
 */
public interface PlatformNetworking {

    /**
     * Registers every payload in {@code payloads}. Call during mod construction.
     *
     * @throws IllegalStateException if payload registration has already happened.
     */
    void register(PayloadRegistrations payloads);
}
