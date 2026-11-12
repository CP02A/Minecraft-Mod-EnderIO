package com.enderio.enderio.content.conduits;

import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitType;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * This class is used to sort conduit types for display.
 * This is needed, so upgrading conduits doesn't require shifting of types, but just recalculating the current connection
 */
@SuppressWarnings("unused")
public class ConduitSorter {
    private static final List<Holder<Conduit<?, ?>>> SORTED_CONDUITS = new ArrayList<>();
    public static void serverSortTypes(MinecraftServer server) {
        var conduitRegistry = server
                .registryAccess()
                .lookupOrThrow(EnderIORegistries.Keys.CONDUIT);
        sortTypes(conduitRegistry);
    }
    /**
     * Client only: called when the client player logs in.
     */
    public static void clientSortTypes(RegistryAccess registries) {
        var conduitRegistry = registries
                .lookupOrThrow(EnderIORegistries.Keys.CONDUIT);
        sortTypes(conduitRegistry);
    }

    private static void sortTypes(Registry<Conduit<?, ?>> registry) {
        SORTED_CONDUITS.clear();

        // Group like types together.
        List<ConduitType<?, ?>> conduitTypes = EnderIORegistries.CONDUIT_TYPE.stream()
                .sorted(Comparator.comparing(
                        i -> Objects.requireNonNull(EnderIORegistries.CONDUIT_TYPE.getKey(i)).toString()))
                .toList();

        List<Holder<Conduit<?, ?>>> sortedConduits = new ArrayList<>();
        for (ConduitType<?, ?> conduitType : conduitTypes) {
            sortedConduits.addAll(gatherConduitsForType(registry, conduitType));
        }
        SORTED_CONDUITS.addAll(sortedConduits);
    }

    private static <T extends Conduit<T, ?>> List<Holder<Conduit<?, ?>>> gatherConduitsForType(
            Registry<Conduit<?, ?>> registry, ConduitType<T, ?> conduitType) {
        return registry.listElements().map(h -> (Holder<Conduit<?, ?>>) h)
                .filter(i -> i.value().type() == conduitType)
                // Group by tier, then by name
                .sorted(new Comparator<Holder<Conduit<?, ?>>>() {
                    @Override
                    public int compare(Holder<Conduit<?, ?>> o1, Holder<Conduit<?, ?>> o2) {
                        return ((T) o1.value()).compareTo((T) o2.value());
                    }
                }.thenComparing(Holder::getRegisteredName))
                .map(i -> (Holder<Conduit<?, ?>>) i)
                .toList();
    }

    public static int getSortIndex(Holder<Conduit<?, ?>> conduit) {
        return SORTED_CONDUITS.indexOf(conduit);
    }
}
