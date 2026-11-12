package com.enderio.enderio.platform.fabric;

import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.AnySoulBindableIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.EmptySoulBindableIngredient;
import com.enderio.enderio.api.soul.binding.ingredients.FilledSoulStorageIngredient;
import com.enderio.enderio.content.machines.MachinesLang;
import com.enderio.enderio.shim.neoforged.neoforge.common.crafting.IngredientType;
import com.enderio.enderio.shim.neoforged.neoforge.registries.NeoForgeRegistries;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * enderio's Fabric entry point ({@code main}); the counterpart of {@code platform.neoforge.NeoForgeEnderIO}. Shared
 * construction work is in {@link EnderIO#init}; this class registers the deferred registers with the shim, the
 * datapack registry and the built-in packs, and wires the shared hooks to Fabric API events
 * ({@link FabricEnderIOEvents}), lookups ({@link FabricEnderIOLookups}) and loot ({@link FabricEnderIOLoot}).
 */
public final class EnderIOFabric implements ModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        // NeoForge registers deferred registers per registry, in the order of the registries; the shim registers
        // immediately. Collect them and register in vanilla registry order (blocks before items, ...), keeping
        // EnderIO.init's order within a registry.
        List<DeferredRegister<?>> registers = new ArrayList<>();
        EnderIO.init(registers::add);
        registers.stream()
            .sorted(Comparator.comparingInt(EnderIOFabric::registryOrder))
            .forEach(EnderIOFabric::register);

        // NeoForge: NewDatapackRegistryEvent#worldRegistry (synced, same codec on both sides).
        DynamicRegistries.registerSynced(EnderIORegistries.Keys.CONDUIT, Conduit.DIRECT_CODEC, Conduit.DIRECT_CODEC);

        registerBuiltinPacks();
        FabricEnderIOEvents.register();
        FabricEnderIOLookups.register();
        FabricEnderIOLoot.register();
    }

    private static int registryOrder(DeferredRegister<?> register) {
        @SuppressWarnings("unchecked")
        var registries = (net.minecraft.core.Registry<Object>) (Object) BuiltInRegistries.REGISTRY;
        Object registry = registries.getValue(register.getRegistryKey().identifier());
        return registry == null ? Integer.MAX_VALUE : registries.getId(registry);
    }

    /**
     * The registrar passed to {@link EnderIO#init}: registers each deferred register with the vanilla registries
     * (shim). The custom ingredient types have no registry on Fabric; they become Fabric custom ingredient
     * serializers with the same ids.
     */
    private static void register(DeferredRegister<?> register) {
        if (register.getRegistryKey() == NeoForgeRegistries.Keys.INGREDIENT_TYPES) {
            registerIngredientTypes(register);
            return;
        }

        register.register();
    }

    // TODO(fabric): replace with the platform ingredient registration once the shared ingredient decoupling lands.
    // NeoForge's recipe JSON key (neoforge:ingredient_type) is not read on Fabric, so datapack recipes with these
    // ingredients do not load yet; ingredients created in code work.
    private static void registerIngredientTypes(DeferredRegister<?> register) {
        Map<String, IngredientType<?>> types = new LinkedHashMap<>();
        types.put("empty_soul_storage", EmptySoulBindableIngredient.TYPE);
        types.put("filled_soul_storage", FilledSoulStorageIngredient.TYPE);
        types.put("any_soul_storage", AnySoulBindableIngredient.TYPE);
        types.put("conduit", ConduitIngredient.TYPE);

        var registered = register.getEntries().stream().map(holder -> holder.getId().getPath()).toList();
        if (!registered.equals(types.keySet().stream().toList())) {
            throw new IllegalStateException("EIOIngredientTypes changed (" + registered + "); update EnderIOFabric");
        }

        types.forEach((name, type) -> {
            type.bindId(EnderIO.rl(name));
            CustomIngredientSerializer.register(type);
        });
    }

    /**
     * NeoForge: {@code AddPackFindersEvent} (feature packs, off by default). The athena resource pack is client-only
     * and comes with the Fabric client.
     */
    private static void registerBuiltinPacks() {
        ModContainer container = FabricLoader.getInstance().getModContainer(EnderIO.MOD_ID).orElseThrow();
        registerFeaturePack(container, "farming_station", MachinesLang.FARMING_STATION_EXPERIMENT);
        registerFeaturePack(container, "enderface", MachinesLang.ENDERFACE_EXPERIMENT);
        registerFeaturePack(container, "niard", MachinesLang.NIARD_EXPERIMENT);
    }

    private static void registerFeaturePack(ModContainer container, String name, Component title) {
        if (!ResourceLoader.registerBuiltinPack(EnderIO.rl(name), "data/enderio/datapacks/" + name, container, title,
            PackActivationType.NORMAL)) {
            LOGGER.warn("Ender IO: could not register the built-in data pack {}", name);
        }
    }
}
