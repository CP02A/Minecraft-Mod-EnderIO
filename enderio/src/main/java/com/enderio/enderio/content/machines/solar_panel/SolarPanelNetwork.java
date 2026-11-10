package com.enderio.enderio.content.machines.solar_panel;

import java.util.IdentityHashMap;
import java.util.Map;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.enderio.core.common.graph.Network;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankNetwork;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankNode;
import com.mojang.datafixers.util.Pair;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class SolarPanelNetwork extends Network<SolarPanelNetwork, SolarPanelNode>
        implements StateSnapshotter<Map<SolarPanelNode, Integer>> {

    public SolarPanelNetwork(SolarPanelNode initialNode) {
        super(initialNode);

        initialNode.makePrimaryNode();
    }

    private SolarPanelNetwork(List<SolarPanelNode> solarPanelNodes, List<Pair<SolarPanelNode, SolarPanelNode>> edges) {
        super(solarPanelNodes, edges);
    }

    private SolarPanelNetwork(List<SolarPanelNode> solarPanelNodes, IndexedEdgeList edges) {
        super(solarPanelNodes, edges);
    }

    private SolarPanelNetwork() {
        super();
    }

    @Override
    protected SolarPanelNetwork createEmpty() {
        return new SolarPanelNetwork();
    }

    public int getTotalEnergyStored() {
        return nodes().stream().mapToInt(SolarPanelNode::getEnergyStored).sum();
    }

    public int getTotalMaxEnergyStored() {
        return nodes().stream().mapToInt(SolarPanelNode::getMaxEnergyStored).sum();
    }

    @Override
    protected void onNodeRemoved(SolarPanelNode node) {
        super.onNodeRemoved(node);

        // If we removed the 'primary', find a new one.
        if (node.isPrimaryNode()) {
            nodes().stream().findFirst().ifPresent(SolarPanelNode::makePrimaryNode);
        }
    }

    @Override
    protected void onGraphSplit(Set<SolarPanelNetwork> newGraphs) {
        super.onGraphSplit(newGraphs);
        newGraphs.forEach(n -> {
            n.nodes().stream().findFirst().ifPresent(SolarPanelNode::makePrimaryNode);
        });
    }

    @Override
    public Map<SolarPanelNode, Integer> createSnapshot() {
        Map<SolarPanelNode, Integer> snapshot = new IdentityHashMap<>();
        for (SolarPanelNode node : nodes()) {
            snapshot.put(node, node.getEnergyStored());
        }

        return snapshot;
    }

    @Override
    public void revertToSnapshot(Map<SolarPanelNode, Integer> snapshot) {
        snapshot.forEach(SolarPanelNode::setEnergyStored);
    }
}
