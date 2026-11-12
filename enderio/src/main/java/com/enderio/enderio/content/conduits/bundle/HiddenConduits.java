package com.enderio.enderio.content.conduits.bundle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Conduits a bundle has in its saved data but cannot use, because their conduit is not in the conduit registry. This
 * happens when the addon or mod that registers them is missing, e.g. the Mekanism and Refined Storage conduits of
 * {@code enderio-modded-conduits} while those mods have no build for this Minecraft version.
 * <p>
 * Their data (the entry in the {@code Conduits} list, the matching entry of the {@code Connections} list and their
 * {@code NodeData} entries) is kept exactly as it was read and written back at the same position, so a later load with
 * the conduit registered again restores them as normal conduits. Hidden conduits do nothing: no rendering, shapes,
 * connections, nodes, ticking or drops. They only count towards {@link ConduitBundleBlockEntity#MAX_CONDUITS}, so a
 * bundle never has more conduits than allowed once they come back.
 * <p>
 * Only the server has them; they are not part of the update tag (the client only gets their number, see
 * {@link ConduitBundleBlockEntity#getHiddenConduitCount()}).
 */
final class HiddenConduits {

    /**
     * @param index       position in the saved {@code Conduits} list
     * @param conduit     the saved conduit entry (normally the conduit id as a string)
     * @param connections the saved connections of the conduit, or null if the list had no entry for it
     */
    private record Entry(int index, Tag conduit, @Nullable Tag connections) {
    }

    /**
     * @param index position in the saved {@code NodeData} list
     * @param tag   the saved entry ({@code {Conduit: ..., Data: ...}})
     */
    private record NodeDataEntry(int index, Tag tag) {
    }

    private final List<Entry> conduits = new ArrayList<>();
    private final List<NodeDataEntry> nodeData = new ArrayList<>();

    void clear() {
        conduits.clear();
        nodeData.clear();
    }

    boolean isEmpty() {
        return conduits.isEmpty() && nodeData.isEmpty();
    }

    int conduitCount() {
        return conduits.size();
    }

    void addConduit(int index, Tag conduit, @Nullable Tag connections) {
        conduits.add(new Entry(index, conduit.copy(), connections == null ? null : connections.copy()));
    }

    void addNodeData(int index, Tag tag) {
        nodeData.add(new NodeDataEntry(index, tag.copy()));
    }

    /**
     * @return the saved ids of the hidden conduits (the raw tag for entries that are not an id).
     */
    List<String> conduitIds() {
        return conduits.stream()
            .map(entry -> entry.conduit().asString().orElseGet(() -> entry.conduit().toString()))
            .toList();
    }

    /**
     * Inserts the hidden entries into the lists the bundle wrote, at their saved positions (or at the end if the list
     * is shorter now). When the visible conduits did not change, the lists come out exactly as they were loaded.
     */
    void writeTo(CompoundTag tag, String conduitsKey, String connectionsKey, String nodeDataKey) {
        if (!conduits.isEmpty()) {
            ListTag conduitList = listOf(tag, conduitsKey);
            ListTag connectionsList = listOf(tag, connectionsKey);

            // Both lists are index-aligned; keep them so if the connections list was cut short somehow.
            while (connectionsList.size() < conduitList.size()) {
                connectionsList.add(new ListTag());
            }

            for (Entry entry : conduits.stream().sorted(Comparator.comparingInt(Entry::index)).toList()) {
                int position = Math.min(entry.index(), conduitList.size());
                conduitList.add(position, entry.conduit().copy());
                connectionsList.add(position, entry.connections() == null ? new ListTag() : entry.connections().copy());
            }
        }

        if (!nodeData.isEmpty()) {
            ListTag nodeDataList = listOf(tag, nodeDataKey);
            for (NodeDataEntry entry : nodeData.stream().sorted(Comparator.comparingInt(NodeDataEntry::index)).toList()) {
                nodeDataList.add(Math.min(entry.index(), nodeDataList.size()), entry.tag().copy());
            }
        }
    }

    private static ListTag listOf(CompoundTag tag, String key) {
        if (tag.get(key) instanceof ListTag list) {
            return list;
        }

        ListTag list = new ListTag();
        tag.put(key, list);
        return list;
    }
}
