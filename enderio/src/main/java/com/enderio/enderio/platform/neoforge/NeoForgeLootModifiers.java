package com.enderio.enderio.platform.neoforge;

import com.enderio.enderio.EnderIO;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Ender IO's global loot modifier serializers. Global loot modifiers only exist on NeoForge; the shared logic is in
 * {@link com.enderio.enderio.content.broken_spawner.BrokenSpawnerLoot} and {@link com.enderio.enderio.init.EIOChestLoot}.
 */
public final class NeoForgeLootModifiers {
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS = DeferredRegister
        .create(NeoForgeRegistries.GLOBAL_LOOT_MODIFIER_SERIALIZERS, EnderIO.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<NeoForgeBrokenSpawnerLootModifier>> BROKEN_SPAWNER_SERIALIZER = SERIALIZERS
        .register("broken_spawner", () -> NeoForgeBrokenSpawnerLootModifier.CODEC);

    private NeoForgeLootModifiers() {
    }

    static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }
}
