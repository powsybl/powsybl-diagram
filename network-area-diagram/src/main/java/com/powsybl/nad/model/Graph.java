/**
 * Copyright (c) 2021, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.nad.model;

import org.jgrapht.alg.util.Pair;
import org.jgrapht.graph.Pseudograph;
import org.jgrapht.graph.WeightedPseudograph;

import java.net.URL;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author Florian Dupuy {@literal <florian.dupuy at rte-france.com>}
 */
public class Graph {

    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final Map<String, BusNode> busNodes = new LinkedHashMap<>();
    private final Map<String, BranchEdge> branchEdges = new LinkedHashMap<>();
    private final List<Injection> injections = new ArrayList<>();
    private double minX = 0;
    private double minY = 0;
    private double maxX = 0;
    private double maxY = 0;

    private final org.jgrapht.Graph<Node, Edge> voltageLevelGraph = new WeightedPseudograph<>(Edge.class);
    private final org.jgrapht.Graph<Node, Edge> busGraph = new Pseudograph<>(Edge.class);
    private final Map<TextEdge, Pair<VoltageLevelNode, TextNode>> textEdges = new LinkedHashMap<>();

    private List<URL> cssUrls;
    private List<String> cssFilenames;

    private List<String> unknownBusStyleClasses = Collections.emptyList();
    private String unknownBusStyle;

    private boolean styleApplied = false;

    public void addNode(Node node) {
        Objects.requireNonNull(node);
        nodes.put(node.getEquipmentId(), node);
        voltageLevelGraph.addVertex(node);
        if (node instanceof VoltageLevelNode) {
            ((VoltageLevelNode) node).getBusNodeStream().forEach(b -> {
                busGraph.addVertex(b);
                busNodes.put(b.getEquipmentId(), b);
            });
        }
        if (node instanceof ThreeWtNode) {
            busGraph.addVertex(node);
        }
        if (node instanceof AcDcConverterNode) {
            busGraph.addVertex(node);
        }
    }

    public void addTextNode(VoltageLevelNode vlNode) {
        Objects.requireNonNull(vlNode);
        addEdge(vlNode,
                new TextNode(vlNode.getLegendSvgId()),
                new TextEdge(vlNode.getLegendEdgeSvgId()));
    }

    public void addEdge(VoltageLevelNode node1, BusNode busNode1,
                        VoltageLevelNode node2, BusNode busNode2, BranchEdge edge) {
        branchEdges.put(edge.getEquipmentId(), edge);
        addVoltageLevelsEdge(node1, node2, edge);
        addBusesEdge(busNode1, busNode2, edge);
    }

    public void addEdge(VoltageLevelNode vlNode, BusNode busNode, ThreeWtNode tNode, ThreeWtEdge edge) {
        addVoltageLevelsEdge(vlNode, tNode, edge);
        addBusesEdge(busNode, tNode, edge);
    }

    /**
     * Add an edge between an AcDcConverterNode and a VoltageLevelNode or a DcStationNode.
     *
     * @param vlNode        The VoltageLevel or DcStationNode to connect with the AcDcConverterNode.
     * @param busNode       The bus node inside the VoltageLevelNode or DcStationNode to connect with the AcDcConverterNode.
     * @param converterNode The node representing an AC-DC converter
     * @param edge          The edge to add between the AcDcConverterNode and the other node.
     */
    public void addEdge(VoltageLevelNode vlNode, BusNode busNode, AcDcConverterNode converterNode, AcDcConverterEdge edge) {
        addVoltageLevelsEdge(vlNode, converterNode, edge);
        addBusesEdge(busNode, converterNode, edge);
    }

    public void addEdge(VoltageLevelNode vlNode, TextNode textNode, TextEdge edge) {
        Objects.requireNonNull(vlNode);
        Objects.requireNonNull(textNode);
        Objects.requireNonNull(edge);
        textEdges.put(edge, Pair.of(vlNode, textNode));
    }

    private void addVoltageLevelsEdge(Node node1, Node node2, Edge edge) {
        Objects.requireNonNull(node1);
        Objects.requireNonNull(node2);
        Objects.requireNonNull(edge);
        voltageLevelGraph.addEdge(node1, node2, edge);
    }

    private void addBusesEdge(BusNode node1, Node node2, Edge edge) {
        Objects.requireNonNull(node1);
        Objects.requireNonNull(node2);
        Objects.requireNonNull(edge);
        if (node1 == BusNode.UNKNOWN || node2 == BusNode.UNKNOWN) {
            busGraph.addVertex(BusNode.UNKNOWN);
        }
        busGraph.addEdge(node1, node2, edge);
    }

    public void addInjection(Injection injection) {
        injections.add(injection);
    }

    public Collection<Injection> getInjections() {
        return injections;
    }

    public Stream<BusNode> getBusNodesStream() {
        return busNodes.values().stream();
    }

    public Stream<Node> getNodesStream() {
        return voltageLevelGraph.vertexSet().stream();
    }

    public Stream<VoltageLevelNode> getVoltageLevelNodesStream() {
        return nodes.values().stream().filter(VoltageLevelNode.class::isInstance).map(VoltageLevelNode.class::cast);
    }

    public Stream<ThreeWtNode> getThreeWtNodesStream() {
        return nodes.values().stream().filter(ThreeWtNode.class::isInstance).map(ThreeWtNode.class::cast);
    }

    /**
     * @return All AcDcConverterNode of the graph.
     */
    public Stream<AcDcConverterNode> getAcDcConverterNodesStream() {
        return nodes.values().stream().filter(AcDcConverterNode.class::isInstance).map(AcDcConverterNode.class::cast);
    }

    /**
     * Get the nodes connected to an AcDcConverterNode
     * @param acDcConverterNode The AcDcConverterNode which neighbors are requested.
     * @return The DcStationNode and the VoltageLevelNode connected to an AcDcConverterNode.
     */
    public Pair<DcStationNode,VoltageLevelNode> getAcDcConverterNodeNeighbors(AcDcConverterNode acDcConverterNode) {
        // Neighbors should be a DcStationNode and a VoltageLevelNode
        List<Node> neighbors = org.jgrapht.Graphs.neighborListOf(voltageLevelGraph, acDcConverterNode);
        DcStationNode dcStationNode = neighbors.stream().filter(DcStationNode.class::isInstance).map(DcStationNode.class::cast).toList().getFirst();
        VoltageLevelNode voltageLevelNode = neighbors.stream().filter(node -> node instanceof VoltageLevelNode && !(node instanceof DcStationNode)).map(VoltageLevelNode.class::cast).toList().getFirst();
        return Pair.of(dcStationNode, voltageLevelNode);
    }

    public Stream<TextNode> getTextNodesStream() {
        return textEdges.values().stream().map(Pair::getSecond);
    }

    public Collection<Pair<VoltageLevelNode, TextNode>> getVoltageLevelTextPairs() {
        return Collections.unmodifiableCollection(textEdges.values());
    }

    public Stream<BranchEdge> getBranchEdgeStream() {
        return branchEdges.values().stream();
    }

    public Collection<BranchEdge> getBranchEdges() {
        return Collections.unmodifiableCollection(branchEdges.values());
    }

    public Collection<Edge> getEdges() {
        return Collections.unmodifiableCollection(voltageLevelGraph.edgeSet());
    }

    public Stream<Edge> getEdgeStream(Node node) {
        return voltageLevelGraph.edgesOf(node).stream();
    }

    public Stream<ThreeWtEdge> getThreeWtEdgeStream(ThreeWtNode node) {
        return voltageLevelGraph.edgesOf(node).stream().filter(ThreeWtEdge.class::isInstance).map(ThreeWtEdge.class::cast);
    }

    /**
     * @param node An AcDcConverterNode
     * @return All edges connected to the AcDcConverterNode.
     */
    public Stream<AcDcConverterEdge> getAcDcConverterEdgeStream(AcDcConverterNode node) {
        return voltageLevelGraph.edgesOf(node).stream().filter(AcDcConverterEdge.class::isInstance).map(AcDcConverterEdge.class::cast);
    }

    public Stream<BranchEdge> getBranchEdgeStream(Node node) {
        return getEdgeStream(node)
                .filter(BranchEdge.class::isInstance)
                .map(BranchEdge.class::cast);
    }

    public Collection<Edge> getBusEdges(BusNode busNode) {
        return busGraph.edgesOf(busNode);
    }

    public Stream<TextEdge> getTextEdgesStream() {
        return textEdges.keySet().stream();
    }

    public List<TextEdge> getTextEdges() {
        return getTextEdgesStream().collect(Collectors.toList());
    }

    public Map<TextEdge, Pair<VoltageLevelNode, TextNode>> getTextEdgesMap() {
        return Collections.unmodifiableMap(textEdges);
    }

    public Stream<BranchEdge> getNonMultiBranchEdgesStream() {
        return voltageLevelGraph.edgeSet().stream()
                .filter(BranchEdge.class::isInstance)
                .map(BranchEdge.class::cast)
                .filter(e -> voltageLevelGraph.getAllEdges(voltageLevelGraph.getEdgeSource(e), voltageLevelGraph.getEdgeTarget(e)).size() == 1);
    }

    public Stream<List<BranchEdge>> getMultiBranchEdgesStream() {
        return voltageLevelGraph.edgeSet().stream()
                .filter(this::isNotALoop)
                .map(e -> voltageLevelGraph.getAllEdges(voltageLevelGraph.getEdgeSource(e), voltageLevelGraph.getEdgeTarget(e)))
                .filter(e -> e.size() > 1)
                .distinct()
                .map(e -> e.stream().filter(BranchEdge.class::isInstance).map(BranchEdge.class::cast).collect(Collectors.toList()))
                .filter(e -> e.size() > 1);
    }

    public Map<VoltageLevelNode, List<BranchEdge>> getLoopBranchEdgesMap() {
        return voltageLevelGraph.vertexSet().stream()
                .map(n -> voltageLevelGraph.getAllEdges(n, n).stream()
                        .filter(BranchEdge.class::isInstance).map(BranchEdge.class::cast)
                        .collect(Collectors.toList()))
                .filter(l -> !l.isEmpty())
                .collect(Collectors.toMap(l -> getVoltageLevelNode1(l.getFirst()), l -> l));
    }

    public Stream<ThreeWtEdge> getThreeWtEdgesStream() {
        return voltageLevelGraph.edgeSet().stream()
                .filter(ThreeWtEdge.class::isInstance)
                .map(ThreeWtEdge.class::cast);
    }

    public List<ThreeWtEdge> getThreeWtEdges() {
        return getThreeWtEdgesStream().collect(Collectors.toList());
    }

    /**
     * @return All edges connecting an AcDcConverterNode to another node.
     */
    public Stream<AcDcConverterEdge> getAcDcConverterEdgesStream() {
        return voltageLevelGraph.edgeSet().stream()
            .filter(AcDcConverterEdge.class::isInstance)
            .map(AcDcConverterEdge.class::cast);
    }

    /**
     * @return All edges connecting an AcDcConverterNode to another node.
     */
    public List<AcDcConverterEdge> getAcDcConverterEdges() {
        return getAcDcConverterEdgesStream().toList();
    }

    public Optional<Node> getNode(String equipmentId) {
        return Optional.ofNullable(nodes.get(equipmentId));
    }

    public Optional<VoltageLevelNode> getVoltageLevelNode(String voltageLevelId) {
        return getNode(voltageLevelId).filter(VoltageLevelNode.class::isInstance).map(VoltageLevelNode.class::cast);
    }

    public VoltageLevelNode getVoltageLevelNode(TextEdge textEdge) {
        return textEdges.get(textEdge).getFirst();
    }

    public BusNode getBusNode(String busId) {
        return busNodes.get(busId);
    }

    public org.jgrapht.Graph<Node, Edge> getJgraphtGraph(boolean includeTextNodes) {
        if (includeTextNodes) {
            org.jgrapht.Graph<Node, Edge> graphWithTextNodes = new WeightedPseudograph<>(Edge.class);
            voltageLevelGraph.vertexSet().forEach(graphWithTextNodes::addVertex);
            voltageLevelGraph.edgeSet().forEach(e -> graphWithTextNodes.addEdge(voltageLevelGraph.getEdgeSource(e), voltageLevelGraph.getEdgeTarget(e), e));
            textEdges.values().forEach(nodePair -> graphWithTextNodes.addVertex(nodePair.getSecond()));
            textEdges.forEach((edge, nodePair) -> {
                graphWithTextNodes.addEdge(nodePair.getFirst(), nodePair.getSecond(), edge);
                graphWithTextNodes.setEdgeWeight(edge, 1);
            });
            return replaceAcDcConverterNodeByEdges(graphWithTextNodes);
        } else {
            return replaceAcDcConverterNodeByEdges(voltageLevelGraph);
        }
    }

    /**
     * For the layout computation, AcDcConverterNode can be eliminated. Indeed, although they might have up to 4 edges in the busGraph, they have exactly two edges in the voltageLevelGraph: a
     * VoltageLevel and a DcStation. We can replace them by a simple edge between the VoltageLevel and the DcStation directly.
     * Then in AbstractLayout, they will be placed at the center of this new edge.
     * @param graph A VoltageLevelGraph, possibly with additional TextNodes
     * @return The same graph, but the AcDcConverterNodes have been replaced by an edge between the DcStationNode and the VoltageLevelNode.
     */
    private org.jgrapht.Graph<Node, Edge> replaceAcDcConverterNodeByEdges(org.jgrapht.Graph<Node, Edge> graph) {
        List<AcDcConverterNode> acDcConverterNodes = getAcDcConverterNodesStream().toList();
        if (acDcConverterNodes.isEmpty()) {
            return graph;
        }
        org.jgrapht.Graph<Node, Edge> graphForLayoutAlgorithm = new WeightedPseudograph<>(Edge.class);
        graph.vertexSet().forEach(graphForLayoutAlgorithm::addVertex);
        graph.edgeSet().forEach(e -> graphForLayoutAlgorithm.addEdge(graph.getEdgeSource(e), graph.getEdgeTarget(e), e));

        for (AcDcConverterNode acDcConverterNode : acDcConverterNodes) {
            // Find the DcStationNode and the VoltageLevelNode
            Pair<DcStationNode, VoltageLevelNode> neighbors = getAcDcConverterNodeNeighbors(acDcConverterNode);
            // Remove the AcDcConverterNode and its edges
            graphForLayoutAlgorithm.removeVertex(acDcConverterNode);
            // Add an edge between the DcStationNode and the VoltageLevelNode
            graphForLayoutAlgorithm.addEdge(neighbors.getFirst(), neighbors.getSecond(), new AcDcConverterEdge(acDcConverterNode.getSvgId(), acDcConverterNode.getEquipmentId()));
        }
        return graphForLayoutAlgorithm;
    }

    public double getWidth() {
        return maxX - minX;
    }

    public double getHeight() {
        return maxY - minY;
    }

    public double getMinX() {
        return minX;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxX() {
        return maxX;
    }

    public double getMaxY() {
        return maxY;
    }

    public void setDimensions(double minX, double maxX, double minY, double maxY) {
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
    }

    public Node getNode1(Edge edge) {
        return voltageLevelGraph.getEdgeSource(edge);
    }

    public Node getNode2(Edge edge) {
        return voltageLevelGraph.getEdgeTarget(edge);
    }

    public VoltageLevelNode getVoltageLevelNode(BranchEdge edge, BranchEdge.Side side) {
        return side == BranchEdge.Side.ONE ? getVoltageLevelNode1(edge) : getVoltageLevelNode2(edge);
    }

    public VoltageLevelNode getVoltageLevelNode1(BranchEdge edge) {
        return (VoltageLevelNode) voltageLevelGraph.getEdgeSource(edge);
    }

    public VoltageLevelNode getVoltageLevelNode2(BranchEdge edge) {
        return (VoltageLevelNode) voltageLevelGraph.getEdgeTarget(edge);
    }

    public VoltageLevelNode getVoltageLevelNode(ThreeWtEdge edge) {
        return (VoltageLevelNode) voltageLevelGraph.getEdgeSource(edge);
    }

    /**
     * @param edge An edge connecting an AcDcConverterNode to another node.
     * @return The node connected to the AcDcConverterNode via the provided edge.
     */
    public VoltageLevelNode getVoltageLevelNode(AcDcConverterEdge edge) {
        return (VoltageLevelNode) voltageLevelGraph.getEdgeSource(edge);
    }

    public ThreeWtNode getThreeWtNode(ThreeWtEdge edge) {
        return (ThreeWtNode) voltageLevelGraph.getEdgeTarget(edge);
    }

    /**
     * @param edge An AcDcConverterEdge.
     * @return The AcDcConverterNode connected to this edge.
     */
    public AcDcConverterNode getAcDcConverterNode(AcDcConverterEdge edge) {
        return (AcDcConverterNode) voltageLevelGraph.getEdgeTarget(edge);
    }

    public BusNode getBusGraphNode(BranchEdge edge, BranchEdge.Side side) {
        return (BusNode) (side == BranchEdge.Side.ONE ? getBusGraphNode1(edge) : getBusGraphNode2(edge));
    }

    public BusNode getBusGraphNode(ThreeWtEdge edge) {
        return (BusNode) getBusGraphNode1(edge);
    }

    /**
     * @param edge An edge connecting an AcDcConverterNode to another node.
     * @return The node connected to the AcDcConverterNode via the provided edge, cast as a BusNode.
     */
    public BusNode getBusGraphNode(AcDcConverterEdge edge) {
        return (BusNode) getBusGraphNode1(edge);
    }

    public Node getBusGraphNode1(Edge edge) {
        return busGraph.getEdgeSource(edge);
    }

    public Node getBusGraphNode2(Edge edge) {
        return busGraph.getEdgeTarget(edge);
    }

    public boolean containsEdge(String equipmentId) {
        return branchEdges.containsKey(equipmentId);
    }

    public boolean containsNode(String equipmentId) {
        return nodes.containsKey(equipmentId);
    }

    public boolean isNotALoop(Edge edge) {
        return getNode1(edge) != getNode2(edge);
    }

    public Map<String, Point> getNodePositions() {
        return getVoltageLevelNodesStream()
                .filter(VoltageLevelNode::isVisible)
                .collect(Collectors.toMap(
                        VoltageLevelNode::getEquipmentId,
                        VoltageLevelNode::getPosition
                ));
    }

    public List<URL> getCssUrls() {
        return cssUrls;
    }

    public void setCssUrls(List<URL> cssUrls) {
        this.cssUrls = cssUrls;
    }

    public List<String> getCssFilenames() {
        return cssFilenames;
    }

    public void setCssFilenames(List<String> cssFilenames) {
        this.cssFilenames = cssFilenames;
    }

    public List<String> getUnknownBusStyleClasses() {
        return unknownBusStyleClasses;
    }

    public void setUnknownBusStyleClasses(List<String> unknownBusStyleClasses) {
        this.unknownBusStyleClasses = unknownBusStyleClasses;
    }

    public String getUnknownBusStyle() {
        return unknownBusStyle;
    }

    public void setUnknownBusStyle(String unknownBusStyle) {
        this.unknownBusStyle = unknownBusStyle;
    }

    public void setStyleApplied() {
        this.styleApplied = true;
    }

    public boolean isStyleApplied() {
        return styleApplied;
    }
}
