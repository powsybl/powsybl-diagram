/**
 * Copyright (c) 2022, RTE (http://www.rte-france.com/)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.svg.metadata;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.powsybl.commons.PowsyblException;
import com.powsybl.commons.json.JsonUtil;
import com.powsybl.diagram.metadata.AbstractMetadata;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.layout.TextPosition;
import com.powsybl.nad.model.*;
import com.powsybl.nad.svg.EdgeInfo;
import com.powsybl.nad.svg.SvgEdgeInfo;
import com.powsybl.nad.svg.SvgParameters;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author Thomas Adam {@literal <tadam at silicom.fr>}
 */
public class DiagramMetadata extends AbstractMetadata<DiagramMetadata> {

    //v 1.0 adds metadata versionning, please note further changes as a comment when version is bumped
    private static final String METADATA_VERSION = "1.0";

    public enum NodeType {
        THREEWT, BOUNDARY, DC_STATION, AC_DC_CONVERTER
    }

    private final LayoutParameters layoutParameters;
    private final SvgParameters svgParameters;
    private final List<BusNodeMetadata> busNodesMetadata = new ArrayList<>();
    private final List<NodeMetadata> nodesMetadata = new ArrayList<>();
    private final List<EdgeMetadata> edgesMetadata = new ArrayList<>();
    private final List<TextNodeMetadata> textNodesMetadata = new ArrayList<>();

    @JsonInclude(JsonInclude.Include.NON_EMPTY) // only serializes it non-empty
    @JsonSetter(nulls = Nulls.AS_EMPTY) // if missing when deserializing creates an empty array
    private final List<InjectionMetadata> injectionsMetadata = new ArrayList<>();

    public DiagramMetadata(LayoutParameters layoutParameters, SvgParameters svgParameters) {
        this.layoutParameters = Objects.requireNonNull(layoutParameters);
        this.svgParameters = Objects.requireNonNull(svgParameters);
        this.metadataVersion = METADATA_VERSION;
    }

    @JsonCreator
    public DiagramMetadata(@JsonProperty("layoutParameters") LayoutParameters layoutParameters,
                           @JsonProperty("svgParameters") SvgParameters svgParameters,
                           @JsonProperty("busNodes") List<BusNodeMetadata> busNodesMetadata,
                           @JsonProperty("nodes") List<NodeMetadata> nodesMetadata,
                           @JsonProperty("injections") List<InjectionMetadata> injectionsMetadata,
                           @JsonProperty("edges") List<EdgeMetadata> edgesMetadata,
                           @JsonProperty("textNodes") List<TextNodeMetadata> textNodesMetadata,
                           @JsonProperty("networkId") String networkId,
                           @JsonProperty("networkName") String networkName,
                           @JsonProperty("networkDate") String networkDate
                           ) {
        super(networkId, networkName, networkDate);
        this.layoutParameters = Objects.requireNonNull(layoutParameters);
        this.svgParameters = Objects.requireNonNull(svgParameters);
        this.busNodesMetadata.addAll(busNodesMetadata);
        this.nodesMetadata.addAll(nodesMetadata);
        this.injectionsMetadata.addAll(injectionsMetadata);
        this.edgesMetadata.addAll(edgesMetadata);
        this.textNodesMetadata.addAll(textNodesMetadata);
        this.metadataVersion = METADATA_VERSION;
    }

    @JsonProperty("busNodes")
    public List<BusNodeMetadata> getBusNodesMetadata() {
        return busNodesMetadata;
    }

    @JsonProperty("nodes")
    public List<NodeMetadata> getNodesMetadata() {
        return nodesMetadata;
    }

    @JsonProperty("injections")
    public List<InjectionMetadata> getInjectionsMetadata() {
        return injectionsMetadata;
    }

    @JsonProperty("edges")
    public List<EdgeMetadata> getEdgesMetadata() {
        return edgesMetadata;
    }

    @JsonProperty("textNodes")
    public List<TextNodeMetadata> getTextNodesMetadata() {
        return textNodesMetadata;
    }

    @JsonProperty("layoutParameters")
    public LayoutParameters getLayoutParameters() {
        return layoutParameters;
    }

    @JsonProperty("svgParameters")
    public SvgParameters getSvgParameters() {
        return svgParameters;
    }

    public DiagramMetadata addMetadata(Graph graph) {
        Objects.requireNonNull(graph);

        if (!graph.isStyleApplied()) {
            throw new PowsyblException("Style must be applied to the graph");
        }

        graph.getVoltageLevelNodesStream().forEach(vlNode -> vlNode.getBusNodeStream().forEach(busNode -> busNodesMetadata.add(new BusNodeMetadata(
                getPrefixedId(busNode.getSvgId()),
                busNode.getEquipmentId(),
                busNode.getNbNeighbouringBusNodes(),
                busNode.getRingIndex(),
                getPrefixedId(vlNode.getSvgId()),
                busNode.getLegend(),
                busNode.getStyleClasses(),
                busNode.getStyle()
        ))));
        graph.getNodesStream().forEach(node -> nodesMetadata.add(createNodeMetadata(node, graph)));
        graph.getVoltageLevelNodesStream().forEach(
                vlNode -> vlNode.getBusNodeStream().forEach(
                        busNode -> busNode.getInjections().forEach(
                                injection -> injectionsMetadata.add(new InjectionMetadata(
                                        injection.getSvgId(),
                                        injection.getEquipmentId(),
                                        injection.getComponentType(),
                                        busNode.getSvgId(),
                                        vlNode.getSvgId(),
                                        injection.getSvgEdgeInfo().map(DiagramMetadata::createEdgeInfoMetadata).orElse(null),
                                        injection.getStyleClasses(),
                                        injection.getStyle()
                                )))));
        graph.getBranchEdgeStream().forEach(edge -> edgesMetadata.add(new EdgeMetadata(
                getPrefixedId(edge.getSvgId()),
                edge.getEquipmentId(),
                getPrefixedId(graph.getNode1(edge).getSvgId()),
                getPrefixedId(graph.getNode2(edge).getSvgId()),
                getPrefixedId(graph.getBusGraphNode1(edge).getSvgId()),
                getPrefixedId(graph.getBusGraphNode2(edge).getSvgId()),
                edge.getType(),
                null,
                !edge.isVisible(BranchEdge.Side.ONE),
                !edge.isVisible(BranchEdge.Side.TWO),
                edge.getSvgEdgeInfo(BranchEdge.Side.ONE).map(DiagramMetadata::createEdgeInfoMetadata).orElse(null),
                edge.getSvgEdgeInfo(BranchEdge.Side.TWO).map(DiagramMetadata::createEdgeInfoMetadata).orElse(null),
                edge.getSvgEdgeInfoMiddle().map(DiagramMetadata::createEdgeInfoMetadata).orElse(null),
                edge.getEdgeStyleInfo(BranchEdge.Side.ONE).styleClasses(),
                edge.getEdgeStyleInfo(BranchEdge.Side.TWO).styleClasses(),
                edge.getEdgeStyleInfo(BranchEdge.Side.ONE).style(),
                edge.getEdgeStyleInfo(BranchEdge.Side.TWO).style(),
                edge.getStyleClasses()
        )));
        graph.getThreeWtEdgesStream().forEach(edge -> addThreeWtEdgeMetadata(edge, graph));
        graph.getAcDcConverterEdgesStream().forEach(edge -> addAcDcConverterEdgeMetadata(edge, graph));
        graph.getVoltageLevelTextPairs().forEach(textPair -> textNodesMetadata.add(new TextNodeMetadata(
                getPrefixedId(textPair.getSecond().getSvgId()),
                textPair.getFirst().getEquipmentId(),
                getPrefixedId(textPair.getFirst().getSvgId()),
                round(textPair.getSecond().getX() - textPair.getFirst().getX()),
                round(textPair.getSecond().getY() - textPair.getFirst().getY()),
                round(textPair.getSecond().getEdgeConnection().x() - textPair.getFirst().getX()),
                round(textPair.getSecond().getEdgeConnection().y() - textPair.getFirst().getY()))));
        return this;
    }

    private void addThreeWtEdgeMetadata(ThreeWtEdge edge, Graph graph) {
        String threeWtNodeSvgId = graph.getThreeWtNode(edge).getSvgId();
        edgesMetadata.add(new EdgeMetadata(
            getPrefixedId(edge.getSvgId()),
            edge.getEquipmentId(),
            getPrefixedId(graph.getVoltageLevelNode(edge).getSvgId()),
            getPrefixedId(threeWtNodeSvgId),
            getPrefixedId(graph.getBusGraphNode(edge).getSvgId()),
            getPrefixedId(threeWtNodeSvgId),
            edge.getType(),
            edge.getSide().name(),
            !edge.isVisible(),
            false,
            edge.getSvgEdgeInfo().map(DiagramMetadata::createEdgeInfoMetadata).orElse(null),
            null,
            null,
            edge.getEdgeStyleInfo().styleClasses(),
            null,
            edge.getEdgeStyleInfo().style(),
            null,
            null
        ));
    }

    /**
     * Add metadata about an AcDcConverterEdge.
     *
     * @param edge  An AcDcConverterEdge.
     * @param graph The graph representation of the network.
     */
    private void addAcDcConverterEdgeMetadata(AcDcConverterEdge edge, Graph graph) {
        String converterNodeSvgId = graph.getAcDcConverterNode(edge).getSvgId();
        edgesMetadata.add(new EdgeMetadata(
            getPrefixedId(edge.getSvgId()),
            edge.getEquipmentId(),
            getPrefixedId(graph.getVoltageLevelNode(edge).getSvgId()),
            getPrefixedId(converterNodeSvgId),
            getPrefixedId(graph.getBusGraphNode(edge).getSvgId()),
            getPrefixedId(converterNodeSvgId),
            edge.getType(),
            edge.getSide().name(),
            !edge.isVisible(),
            false,
            null,
            null,
            null,
            edge.getEdgeStyleInfo().styleClasses(),
            null,
            edge.getEdgeStyleInfo().style(),
            null,
            null
        ));
    }

    private String findNodeType(Node node) {
        if (node instanceof BoundaryNode) {
            return NodeType.BOUNDARY.name();
        } else if (node instanceof ThreeWtNode) {
            return NodeType.THREEWT.name();
        } else if (node instanceof DcStationNode) {
            return NodeType.DC_STATION.name();
        } else if (node instanceof AcDcConverterNode) {
            return NodeType.AC_DC_CONVERTER.name();
        }
        return null;
    }

    private NodeMetadata createNodeMetadata(Node node, Graph graph) {
        String nodeType = findNodeType(node);
        if (node instanceof VoltageLevelNode vlNode) {
            return new NodeMetadata(
                    getPrefixedId(node.getSvgId()),
                    node.getEquipmentId(),
                    round(node.getX()),
                    round(node.getY()),
                    node.isFictitious(),
                    !vlNode.isVisible(),
                    vlNode.getLegendSvgId(),
                    vlNode.getLegendEdgeSvgId(),
                    vlNode.getLegendHeader(),
                    vlNode.getLegendFooter(),
                    nodeType,
                    vlNode.hasUnknownBusNode(),
                    vlNode.hasUnknownBusNode() ? graph.getUnknownBusStyleClasses() : Collections.emptyList(),
                    vlNode.hasUnknownBusNode() ? graph.getUnknownBusStyle() : null,
                    vlNode.getStyleClasses()
            );
        } else {
            return new NodeMetadata(
                    getPrefixedId(node.getSvgId()),
                    node.getEquipmentId(),
                    round(node.getX()),
                    round(node.getY()),
                    node.isFictitious(),
                    false,
                    null,
                    null,
                    null,
                    null,
                    nodeType,
                    false,
                    Collections.emptyList(),
                    null,
                    node.getStyleClasses()
                    );
        }
    }

    private static EdgeInfoMetadata createEdgeInfoMetadata(SvgEdgeInfo svgEdgeInfo) {
        EdgeInfo edgeInfo = svgEdgeInfo.edgeInfo();
        return new EdgeInfoMetadata(svgEdgeInfo.svgId(),
                edgeInfo.getInfoTypeA(),
                edgeInfo.getInfoTypeB(),
                edgeInfo.getDirection().map(Enum::name).orElse(null),
                edgeInfo.getDirectionA().map(Enum::name).orElse(null),
                edgeInfo.getDirectionB().map(Enum::name).orElse(null),
                edgeInfo.getLabelA().orElse(null),
                edgeInfo.getLabelB().orElse(null),
                edgeInfo.getComponentType().orElse(null));
    }

    private String getPrefixedId(String id) {
        return svgParameters.getSvgPrefix() + id;
    }

    private double round(double number) {
        return Math.round(number * 100.0) / 100.0;
    }

    public static DiagramMetadata parseJson(Path file) {
        Objects.requireNonNull(file);
        try (Reader reader = Files.newBufferedReader(file)) {
            return parseJson(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static DiagramMetadata parseJson(InputStream inputStream) {
        Objects.requireNonNull(inputStream);
        ObjectMapper objectMapper = JsonUtil.createObjectMapper();
        try {
            return objectMapper.readValue(inputStream, DiagramMetadata.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static DiagramMetadata parseJson(Reader reader) {
        Objects.requireNonNull(reader);
        ObjectMapper objectMapper = JsonUtil.createObjectMapper();
        try {
            return objectMapper.readValue(reader, DiagramMetadata.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @JsonIgnore
    public Map<String, Point> getFixedPositions() {
        return nodesMetadata.stream().collect(Collectors.toMap(NodeMetadata::getEquipmentId, NodeMetadata::getPosition));
    }

    @JsonIgnore
    public Map<String, TextPosition> getFixedTextPositions() {
        return textNodesMetadata.stream().collect(Collectors.toMap(TextNodeMetadata::getEquipmentId, TextNodeMetadata::getTextPosition));
    }
}
