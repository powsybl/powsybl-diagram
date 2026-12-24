/**
 * Copyright (c) 2021, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.nad.build.iidm;

import com.powsybl.commons.PowsyblException;
import com.powsybl.diagram.util.IidmUtil;
import com.powsybl.iidm.network.*;
import com.powsybl.iidm.network.Identifiable;
import com.powsybl.nad.build.GraphBuilder;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.model.*;
import com.powsybl.nad.model.Injection;
import com.powsybl.nad.svg.*;
import com.powsybl.nad.svg.iidm.DefaultLabelProvider;
import com.powsybl.nad.utils.iidm.IidmUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * @author Florian Dupuy {@literal <florian.dupuy at rte-france.com>}
 */
public class NetworkGraphBuilder implements GraphBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(NetworkGraphBuilder.class);

    private final Network network;
    private final Predicate<VoltageLevel> voltageLevelFilter;
    private final LabelProvider labelProvider;
    private final IdProvider idProvider;
    private final boolean injectionsAdded;

    public NetworkGraphBuilder(Network network, Predicate<VoltageLevel> voltageLevelFilter, LabelProvider labelProvider, LayoutParameters layoutParameters, IdProvider idProvider) {
        this.network = Objects.requireNonNull(network);
        this.voltageLevelFilter = voltageLevelFilter;
        this.labelProvider = labelProvider;
        this.idProvider = Objects.requireNonNull(idProvider);
        this.injectionsAdded = layoutParameters.isInjectionsAdded();
    }

    public NetworkGraphBuilder(Network network, Predicate<VoltageLevel> voltageLevelFilter, LayoutParameters layoutParameters) {
        this(network, voltageLevelFilter, new DefaultLabelProvider(network, new SvgParameters()), layoutParameters, new IntIdProvider());
    }

    public NetworkGraphBuilder(Network network, LayoutParameters layoutParameters) {
        this(network, VoltageLevelFilter.NO_FILTER, layoutParameters);
    }

    @Override
    public Graph buildGraph() {
        Graph graph = new Graph();
        List<VoltageLevel> voltageLevelsVisible = getVoltageLevels();
        List<VoltageLevel> voltageLevelsInvisible = VoltageLevelFilter.getNextDepthVoltageLevels(voltageLevelsVisible)
                .stream()
                .sorted(Comparator.comparing(VoltageLevel::getId))
                .toList();
        voltageLevelsVisible.forEach(vl -> addVoltageLevelGraphNode(vl, graph, true, injectionsAdded));
        voltageLevelsInvisible.forEach(vl -> addVoltageLevelGraphNode(vl, graph, false, false));
        voltageLevelsVisible.forEach(vl -> addGraphEdges(vl, graph));

        // DC part
        if (voltageLevelFilter == VoltageLevelFilter.NO_FILTER) {  // TODO in a future PR : extend VoltageLevelFilter to consider DC stations
            List<DcStation> dcStationsVisible = getDcStations();
            dcStationsVisible.forEach(dcStation -> addDcStationGraphNode(dcStation, graph, true));
            dcStationsVisible.forEach(dcStation -> addGraphEdges(dcStation, graph));
        } else if (network.getDcStationCount() > 0) {
            LOGGER.warn("The DC stations of the network are not represented, because the voltage level filter is not set to 'NO_FILTER'");
        }

        return graph;
    }

    public List<VoltageLevel> getVoltageLevels() {
        return network.getVoltageLevelStream()
                .filter(voltageLevelFilter)
                .sorted(Comparator.comparing(VoltageLevel::getId))
                .toList();
    }

    /**
     * Check that all DC nodes in the network have a DC station, that both DC terminals of each AC-DC converter
     * are in the same DC station, and return the DC stations.
     *
     * @return A list of DcStation in the network.
     */
    private List<DcStation> getDcStations() {
        List<String> dcNodesWithoutStations = network.getDcNodeStream()
            .filter(dcNode -> dcNode.getDcStation().isEmpty())
            .map(DcNode::getId)
            .sorted()
            .toList();
        if (!dcNodesWithoutStations.isEmpty()) {
            throw new PowsyblException("The following DC nodes do not have a DC station: " + dcNodesWithoutStations);
        }
        // Allowed by IIDM, but physically meaningless: a converter located in two  DC stations is rejected
        List<String> convertersInTwoDcStations = Stream.<AcDcConverter<?>>concat(network.getVoltageSourceConverterStream(), network.getLineCommutatedConverterStream())
            .filter(converter -> converter.getDcTerminal1().getDcNode().getNullableDcStation() != converter.getDcTerminal2().getDcNode().getNullableDcStation())
            .map(AcDcConverter::getId)
            .sorted()
            .toList();
        if (!convertersInTwoDcStations.isEmpty()) {
            throw new PowsyblException("The following AC-DC converters are connected to two different DC stations: " + convertersInTwoDcStations);
        }
        return network.getDcStationStream()
            .filter(dcStation -> !dcStation.getDcNodeStream().toList().isEmpty())
            .sorted(Comparator.comparing(DcStation::getId))
            .toList();
    }

    private VoltageLevelNode addVoltageLevelGraphNode(VoltageLevel vl, Graph graph, boolean visible, boolean injectionsAdded) {
        VoltageLevelLegend voltageLevelLegend = labelProvider.getVoltageLevelLegend(vl.getId());
        VoltageLevelNode vlNode = new VoltageLevelNode(idProvider, vl.getId(), vl.getNameOrId(), vl.isFictitious(), visible,
                voltageLevelLegend.legendHeader(), voltageLevelLegend.legendFooter());
        Map<String, List<Injection>> injectionsMap = new HashMap<>();
        if (injectionsAdded) {
            fillInjectionsMap(vl, graph, injectionsMap);
        }
        vl.getBusView().getBusStream()
                .map(bus -> new BusNode(idProvider, bus.getId(),
                        injectionsMap.getOrDefault(bus.getId(), Collections.emptyList()),
                        voltageLevelLegend.getBusLegend(bus.getId())))
                .forEach(vlNode::addBusNode);
        graph.addNode(vlNode);
        if (visible) {
            graph.addTextNode(vlNode);
        }
        return vlNode;
    }

    /**
     * Create a DcStationNode and add it to the graph.
     *
     * @param dcStation The IIDM DcStation.
     * @param graph     The graph representation of the network.
     * @param visible   Whether the node should be visible.
     * @return The newly created DcStationNode.
     */
    private DcStationNode addDcStationGraphNode(DcStation dcStation, Graph graph, boolean visible) {
        // TODO in a future PR : handle legends via the label provider
        List<String> dcStationLegendHeader = List.of(dcStation.getId());
        DcStationNode dcStationNode = new DcStationNode(idProvider, dcStation.getId(), dcStation.getNameOrId(), dcStation.isFictitious(), visible, dcStationLegendHeader);

        dcStation.getDcNodeStream().map(DcNode::getDcBus)
            .filter(Objects::nonNull)
            .distinct()
            .map(bus -> new BusNode(idProvider, bus.getId(), Collections.emptyList(), ""))
            .forEach(dcStationNode::addBusNode);

        graph.addNode(dcStationNode);
        if (visible) {
            graph.addTextNode(dcStationNode);
        }
        return dcStationNode;
    }

    private void fillInjectionsMap(VoltageLevel vl, Graph graph, Map<String, List<Injection>> injectionsMap) {
        vl.getGenerators().forEach(g -> addInjection(graph, g, injectionsMap));
        vl.getLoads().forEach(l -> addInjection(graph, l, injectionsMap));
        vl.getShuntCompensators().forEach(sc -> addInjection(graph, sc, injectionsMap));
        vl.getBatteries().forEach(b -> addInjection(graph, b, injectionsMap));
        vl.getStaticVarCompensators().forEach(svc -> addInjection(graph, svc, injectionsMap));
        vl.getVscConverterStations().forEach(vsc -> {
            if (vsc.getHvdcLine() == null) {
                addInjection(graph, vsc, injectionsMap);
            }
        });
        vl.getLccConverterStations().forEach(lcc -> {
            if (lcc.getHvdcLine() == null) {
                addInjection(graph, lcc, injectionsMap);
            }
        });
    }

    private void addInjection(Graph graph, com.powsybl.iidm.network.Injection<?> inj, Map<String, List<Injection>> injectionsMap) {
        Bus connectableBus = inj.getTerminal().getBusView().getConnectableBus();
        if (connectableBus != null) {
            injectionsMap.computeIfAbsent(connectableBus.getId(), k -> new ArrayList<>())
                .add(createInjectionFromIidm(graph, inj));
        }
    }

    private Injection createInjectionFromIidm(Graph graph, com.powsybl.iidm.network.Injection<?> inj) {
        Injection.Type injectionType = getInjectionType(inj);
        EdgeInfo edgeInfo = labelProvider.getInjectionEdgeInfo(inj.getId()).orElse(null);
        Injection injDiagram = new Injection(idProvider, inj.getId(), inj.getNameOrId(), injectionType, edgeInfo);
        graph.addInjection(injDiagram);
        return injDiagram;
    }

    private static Injection.Type getInjectionType(com.powsybl.iidm.network.Injection<?> inj) {
        return switch (inj.getType()) {
            case GENERATOR -> getGeneratorType((Generator) inj);
            case BATTERY -> Injection.Type.BATTERY;
            case LOAD -> Injection.Type.LOAD;
            case SHUNT_COMPENSATOR -> getShuntCompensatorType((ShuntCompensator) inj);
            case STATIC_VAR_COMPENSATOR -> Injection.Type.STATIC_VAR_COMPENSATOR;
            case HVDC_CONVERTER_STATION -> getInjectionTypeForHvdcConverterStation((HvdcConverterStation<?>) inj);
            default -> throw new AssertionError("Unexpected injection type: " + inj.getType());
        };
    }

    private static Injection.Type getGeneratorType(Generator generator) {
        return switch (generator.getEnergySource()) {
            case HYDRO -> Injection.Type.GENERATOR_HYDRO;
            case NUCLEAR -> Injection.Type.GENERATOR_NUCLEAR;
            case WIND -> Injection.Type.GENERATOR_WIND;
            case THERMAL -> Injection.Type.GENERATOR_THERMAL;
            case SOLAR -> Injection.Type.GENERATOR_SOLAR;
            case OTHER -> Injection.Type.GENERATOR;
        };
    }

    private static Injection.Type getInjectionTypeForHvdcConverterStation(HvdcConverterStation<?> hvdcConverterStation) {
        return switch (hvdcConverterStation.getHvdcType()) {
            case LCC -> Injection.Type.LCC;
            case VSC -> Injection.Type.VSC;
        };
    }

    private static Injection.Type getShuntCompensatorType(ShuntCompensator shuntCompensator) {
        return IidmUtil.isCapacitor(shuntCompensator) ? Injection.Type.SHUNT_COMPENSATOR_CAPACITOR : Injection.Type.SHUNT_COMPENSATOR_INDUCTOR;
    }

    private void addGraphEdges(VoltageLevel vl, Graph graph) {
        vl.getLineStream().sorted(Comparator.comparing(Line::getId)).forEach(l -> visitLine(vl, l, graph));
        vl.getTwoWindingsTransformerStream().sorted(Comparator.comparing(TwoWindingsTransformer::getId)).forEach(twt -> visitTwoWindingsTransformer(vl, twt, graph));
        vl.getThreeWindingsTransformerStream().sorted(Comparator.comparing(ThreeWindingsTransformer::getId)).forEach(thwt -> visitThreeWindingsTransformer(vl, thwt, graph));
        vl.getBoundaryLineStream().sorted(Comparator.comparing(BoundaryLine::getId)).forEach(dl -> visitBoundaryLine(dl, graph));
        vl.getConnectableStream(HvdcConverterStation.class).sorted(Comparator.comparing(HvdcConverterStation::getId)).forEach(hvdc -> visitHvdcConverterStation(hvdc, graph));
    }

    /**
     * Create an edge in the graph for each DC Line and AC-DC converter connected to the DC station.
     *
     * @param dcStation The IIDM DcStation.
     * @param graph     The graph representation of the network.
     */
    private void addGraphEdges(DcStation dcStation, Graph graph) {
        dcStation.getDcNodeStream().flatMap(DcNode::getDcLineStream).sorted(Comparator.comparing(DcLine::getId)).forEach(l -> visitDcLine(dcStation, l, graph));
        // Converters which both DC nodes are in the DC station. Converters spanning two DC stations are rejected in getDcStations()
        dcStation.getVoltageSourceConverterStream().sorted(Comparator.comparing(AcDcConverter::getId)).forEach(c -> visitAcDcConverter(c, graph));
        dcStation.getLineCommutatedConverterStream().sorted(Comparator.comparing(AcDcConverter::getId)).forEach(c -> visitAcDcConverter(c, graph));
    }

    private void visitLine(VoltageLevel vl, Line line, Graph graph) {
        addEdge(graph, line, vl, BranchEdge.LINE_EDGE);
    }

    private void visitTwoWindingsTransformer(VoltageLevel vl, TwoWindingsTransformer twt, Graph graph) {
        addEdge(graph, twt, vl, twt.hasPhaseTapChanger() ? BranchEdge.PST_EDGE : BranchEdge.TWO_WT_EDGE);
    }

    private void visitThreeWindingsTransformer(VoltageLevel vl, ThreeWindingsTransformer thwt, Graph graph) {
        // check if the transformer was not already added (at the other sides of the transformer)
        if (graph.containsNode(thwt.getId())) {
            return;
        }

        ThreeWtNode tn = new ThreeWtNode(idProvider, thwt.getId(), thwt.getNameOrId());
        graph.addNode(tn);

        ThreeSides side = Arrays.stream(ThreeSides.values())
                .filter(streamedSide -> thwt.getLeg(streamedSide).getTerminal().getVoltageLevel() == vl)
                .findFirst()
                .orElseThrow(IllegalStateException::new);

        for (ThreeSides s : getSidesArray(side)) {
            addThreeWtEdge(graph, thwt, tn, s);
        }
    }

    private void visitBoundaryLine(BoundaryLine dl, Graph graph) {
        if (!dl.isPaired()) {
            BoundaryNode boundaryNode = new BoundaryNode(idProvider, dl.getId(), dl.getNameOrId());
            BusNode boundaryBusNode = new BoundaryBusNode(idProvider, dl.getId());
            boundaryNode.addBusNode(boundaryBusNode);
            graph.addNode(boundaryNode);
            addEdge(graph, dl, boundaryNode, boundaryBusNode);
        } else {
            dl.getTieLine().ifPresent(tieLine -> visitTieLine(tieLine, dl, graph));
        }
    }

    private void visitTieLine(TieLine tieLine, BoundaryLine dl, Graph graph) {
        addEdge(graph, tieLine, dl.getTerminal().getVoltageLevel(), BranchEdge.TIE_LINE_EDGE);
    }

    private void visitHvdcConverterStation(HvdcConverterStation<?> converterStation, Graph graph) {
        // check if the hvdc line was not already added (at the other side of the line)
        HvdcLine hvdcLine = converterStation.getHvdcLine();
        if (hvdcLine == null || graph.containsEdge(hvdcLine.getId())) {
            return;
        }

        TwoSides otherSide = (hvdcLine.getConverterStation1().getId().equals(converterStation.getId()))
                ? TwoSides.TWO : TwoSides.ONE;

        Terminal terminal = converterStation.getTerminal();
        Terminal otherSideTerminal = hvdcLine.getConverterStation(otherSide).getTerminal();

        String edgeType = switch (converterStation.getHvdcType()) {
            case LCC -> BranchEdge.HVDC_LINE_LCC_EDGE;
            case VSC -> BranchEdge.HVDC_LINE_VSC_EDGE;
        };

        addEdge(graph, terminal, otherSideTerminal, hvdcLine, edgeType, otherSide == TwoSides.ONE);
    }

    /**
     * Add an edge from a DcLine
     *
     * @param dcStation The IIDM DcStation.
     * @param dcLine    The IIDM DcLine
     * @param graph     The graph representation of the network.
     */
    private void visitDcLine(DcStation dcStation, DcLine dcLine, Graph graph) {
        addDcLineEdge(graph, dcLine, dcStation);
    }

    /**
     * Create a node for the AC-DC converter and an edge for each of its terminals.
     *
     * @param converter The IIDM AcDcConverter
     * @param graph     The graph representation of the network.
     */
    private void visitAcDcConverter(AcDcConverter<?> converter, Graph graph) {
        // check if the converter was not already added (at the other sides of the converter)
        if (graph.containsNode(converter.getId())) {
            return;
        }

        AcDcConverterNode converterNode = new AcDcConverterNode(idProvider, converter.getId(), converter.getNameOrId());
        graph.addNode(converterNode);

        addConverterDcEdge(graph, converter, converterNode, TerminalNumber.ONE);
        addConverterDcEdge(graph, converter, converterNode, TerminalNumber.TWO);
        addConverterAcEdge(graph, converter, converterNode, TerminalNumber.ONE);
        if (converter.getTerminal2().isPresent()) {
            addConverterAcEdge(graph, converter, converterNode, TerminalNumber.TWO);
        }
    }

    private void addEdge(Graph graph, Branch<?> branch, VoltageLevel vl, String edgeType) {
        TwoSides side = branch.getTerminal(TwoSides.ONE).getVoltageLevel() == vl ? TwoSides.ONE : TwoSides.TWO;
        // check if the edge was not already added (at the other side of the transformer)
        if (graph.containsEdge(branch.getId())) {
            return;
        }

        Terminal terminalA = branch.getTerminal(side);
        Terminal terminalB = branch.getTerminal(IidmUtils.getOpposite(side));

        addEdge(graph, terminalA, terminalB, branch, edgeType, side == TwoSides.TWO);
    }

    private void addEdge(Graph graph, Terminal terminalA, Terminal terminalB, Identifiable<?> identifiable, String edgeType, boolean terminalsInReversedOrder) {
        VoltageLevelNode vlNodeA = getVoltageLevelNode(graph, terminalA);
        VoltageLevelNode vlNodeB = getVoltageLevelNode(graph, terminalB);

        BusNode busNodeA = getBusNode(graph, terminalA);
        BusNode busNodeB = getBusNode(graph, terminalB);

        addBranchEdge(graph, vlNodeA, vlNodeB, busNodeA, busNodeB, identifiable, edgeType, terminalsInReversedOrder);
    }

    /**
     * Helper method to add a branch edge.
     *
     * @param graph                    The graph representation of the network.
     * @param vlNodeA                  A first node in the VoltageLevel graph.
     * @param vlNodeB                  A second node in the VoltageLevel graph.
     * @param busNodeA                 A first node in the Bus graph.
     * @param busNodeB                 A second node in the Bus graph.
     * @param identifiable             The IIDM identifiable represented by the edge.
     * @param edgeType                 The edge type. See {@code BranchEdge}.
     * @param terminalsInReversedOrder If true, the edge goes from B to A, else from A to B.
     */
    private void addBranchEdge(Graph graph, VoltageLevelNode vlNodeA, VoltageLevelNode vlNodeB, BusNode busNodeA, BusNode busNodeB, Identifiable<?> identifiable, String edgeType,
                               boolean terminalsInReversedOrder) {
        String branchId = identifiable.getId();
        EdgeInfo edgeInfo1 = labelProvider.getBranchEdgeInfo(branchId, BranchEdge.Side.ONE, edgeType).orElse(null);
        EdgeInfo edgeInfo2 = labelProvider.getBranchEdgeInfo(branchId, BranchEdge.Side.TWO, edgeType).orElse(null);
        EdgeInfo edgeInfoMiddle = labelProvider.getBranchEdgeInfo(branchId, edgeType).orElse(null);

        BranchEdge edge = new BranchEdge(idProvider, branchId, identifiable.getNameOrId(), edgeType,
            edgeInfo1, edgeInfo2, edgeInfoMiddle);
        if (!terminalsInReversedOrder) {
            graph.addEdge(vlNodeA, busNodeA, vlNodeB, busNodeB, edge);
        } else {
            graph.addEdge(vlNodeB, busNodeB, vlNodeA, busNodeA, edge);
        }
    }

    private void addThreeWtEdge(Graph graph, ThreeWindingsTransformer twt, ThreeWtNode tn, ThreeSides side) {
        Terminal terminal = twt.getTerminal(side);
        VoltageLevelNode vlNode = getVoltageLevelNode(graph, terminal);
        String type = twt.getLeg(side).hasPhaseTapChanger() ? ThreeWtEdge.PST_EDGE : ThreeWtEdge.THREE_WT_EDGE;
        ThreeWtEdge.Side twtEdgeSide = IidmUtils.getThreeWtEdgeSideFromIidmSide(side);

        EdgeInfo edgeInfo = labelProvider.getThreeWindingTransformerEdgeInfo(twt.getId(), twtEdgeSide).orElse(null);
        ThreeWtEdge edge = new ThreeWtEdge(idProvider,
                twt.getId(), twt.getNameOrId(), twtEdgeSide,
                type, vlNode.isVisible(), edgeInfo);
        graph.addEdge(vlNode, getBusNode(graph, terminal), tn, edge);
    }

    private void addEdge(Graph graph, BoundaryLine dl, BoundaryNode boundaryVlNode, BusNode boundaryBusNode) {
        Terminal terminal = dl.getTerminal();
        VoltageLevelNode vlNode = getVoltageLevelNode(graph, terminal);

        String branchType = BranchEdge.BOUNDARY_LINE_EDGE;
        EdgeInfo edgeInfo = labelProvider.getBranchEdgeInfo(dl.getId(), BranchEdge.Side.ONE, branchType).orElse(null);
        BranchEdge edge = new BranchEdge(idProvider,
                dl.getId(), dl.getNameOrId(), branchType, edgeInfo, null, null);
        graph.addEdge(vlNode, getBusNode(graph, terminal), boundaryVlNode, boundaryBusNode, edge);
    }

    /**
     * Add an edge from a DcLine
     *
     * @param graph     The graph representation of the network.
     * @param dcLine    The IIDM DcLine
     * @param dcStation The IIDM DcStation.
     */
    private void addDcLineEdge(Graph graph, DcLine dcLine, DcStation dcStation) {
        TwoSides side = dcLine.getDcTerminal(TwoSides.ONE).getDcNode().getNullableDcStation() == dcStation ? TwoSides.ONE : TwoSides.TWO;
        // check if the edge was not already added
        if (graph.containsEdge(dcLine.getId())) {
            return;
        }

        DcTerminal terminalA = dcLine.getDcTerminal(side);
        DcTerminal terminalB = dcLine.getDcTerminal(IidmUtils.getOpposite(side));

        VoltageLevelNode dcStationA = getDcStationNode(graph, terminalA);
        VoltageLevelNode dcStationB = getDcStationNode(graph, terminalB);

        BusNode busNodeA = getBusNode(graph, terminalA);
        BusNode busNodeB = getBusNode(graph, terminalB);

        addBranchEdge(graph, dcStationA, dcStationB, busNodeA, busNodeB, dcLine, BranchEdge.DC_LINE_EDGE, side == TwoSides.TWO);
    }

    /**
     * Add an edge between an AC-DC converter and a DC station.
     *
     * @param graph          The graph representation of the network.
     * @param converter      The IIDM AcDcConverter.
     * @param converterNode  The AcDcConverterNode in the graph.
     * @param terminalNumber The DC terminal number which the edge should represent.
     */
    private void addConverterDcEdge(Graph graph, AcDcConverter<?> converter, AcDcConverterNode converterNode, TerminalNumber terminalNumber) {
        DcTerminal terminal = converter.getDcTerminal(terminalNumber);
        VoltageLevelNode dcStationNode = getDcStationNode(graph, terminal);
        AcDcConverterEdge.Side convEdgeSide = terminalNumber == TerminalNumber.ONE ? AcDcConverterEdge.Side.DC_ONE : AcDcConverterEdge.Side.DC_TWO;

        AcDcConverterEdge edge = new AcDcConverterEdge(idProvider, converter.getId(), converter.getNameOrId(), convEdgeSide, dcStationNode.isVisible());
        graph.addEdge(dcStationNode, getBusNode(graph, terminal), converterNode, edge);
    }

    /**
     * Add an edge between an AC-DC converter and a VoltageLevel.
     *
     * @param graph          The graph representation of the network.
     * @param converter      The IIDM AcDcConverter.
     * @param converterNode  The AcDcConverterNode in the graph.
     * @param terminalNumber The AC terminal number which the edge should represent.
     */
    private void addConverterAcEdge(Graph graph, AcDcConverter<?> converter, AcDcConverterNode converterNode, TerminalNumber terminalNumber) {
        Terminal terminal = converter.getTerminal(terminalNumber).orElseThrow();
        VoltageLevelNode vlNode = getVoltageLevelNode(graph, terminal);
        AcDcConverterEdge.Side convEdgeSide = terminalNumber == TerminalNumber.ONE ? AcDcConverterEdge.Side.AC_ONE : AcDcConverterEdge.Side.AC_TWO;

        AcDcConverterEdge edge = new AcDcConverterEdge(idProvider, converter.getId(), converter.getNameOrId(), convEdgeSide, vlNode.isVisible());
        graph.addEdge(vlNode, getBusNode(graph, terminal), converterNode, edge);
    }

    private BusNode getBusNode(Graph graph, Terminal terminal) {
        Bus connectableBusA = terminal.getBusView().getConnectableBus();
        if (connectableBusA == null) {
            graph.getVoltageLevelNode(terminal.getVoltageLevel().getId()).ifPresent(vlNode -> vlNode.setHasUnknownBusNode(true));
            return BusNode.UNKNOWN;
        }
        return graph.getBusNode(connectableBusA.getId());
    }

    /**
     * Get the node in the bus graph from a DC terminal
     *
     * @param graph    The graph representation of the network.
     * @param terminal An IIDM DC terminal
     * @return The node in the bus graph corresponding to the terminal.
     */
    private BusNode getBusNode(Graph graph, DcTerminal terminal) {
        DcBus dcBus = terminal.getDcBus();
        if (dcBus == null) {
            graph.getVoltageLevelNode(terminal.getDcNode().getNullableDcStation().getId()).ifPresent(vlNode -> vlNode.setHasUnknownBusNode(true));
            return BusNode.UNKNOWN;
        }
        return graph.getBusNode(dcBus.getId());
    }

    private VoltageLevelNode getVoltageLevelNode(Graph graph, Terminal terminal) {
        return graph.getVoltageLevelNode(terminal.getVoltageLevel().getId())
                .orElseThrow(() -> new PowsyblException("Cannot add edge, corresponding voltage level is unknown: '" + terminal.getVoltageLevel().getId() + "'"));
    }

    /**
     * Get the node in the voltage level graph from a DC terminal
     *
     * @param graph    The graph representation of the network.
     * @param terminal An IIDM DC terminal
     * @return The node in the voltage level graph corresponding to the terminal.
     */
    private VoltageLevelNode getDcStationNode(Graph graph, DcTerminal terminal) {
        return graph.getVoltageLevelNode(terminal.getDcNode().getNullableDcStation().getId())
            .orElseThrow(() -> new PowsyblException("Cannot add edge, corresponding DC station is unknown: '" + terminal.getDcNode().getNullableDcStation().getId() + "'"));
    }

    private ThreeSides[] getSidesArray(ThreeSides sideA) {
        return new ThreeSides[] {sideA, ThreeSides.valueOf(getNextSideNum(sideA.getNum(), 1)), ThreeSides.valueOf(getNextSideNum(sideA.getNum(), 2))};
    }

    private int getNextSideNum(int sideNum, int steps) {
        return (sideNum + steps + 2) % 3 + 1;
    }

    public static void applyStyle(Graph graph, StyleProvider styleProvider) {
        Objects.requireNonNull(graph);
        Objects.requireNonNull(styleProvider);

        graph.getVoltageLevelNodesStream().forEach(vlNode -> {
            vlNode.setStyleClasses(styleProvider.getNodeStyleClasses(vlNode));
            vlNode.setHighlightStyleClasses(styleProvider.getHighlightNodeStyleClasses(vlNode));
        });

        // Bus nodes depend on bus index assigned during layout
        graph.getBusNodesStream().forEach(busNode -> {
            busNode.setStyleClasses(styleProvider.getBusNodeStyleClasses(busNode));
            busNode.setStyle(styleProvider.getBusNodeStyle(busNode));
        });

        graph.getThreeWtNodesStream().forEach(tn ->
            tn.setStyleClasses(styleProvider.getNodeStyleClasses(tn)));

        graph.getInjections().forEach(injection -> {
            injection.setStyleClasses(styleProvider.getInjectionStyleClasses(injection));
            injection.setStyle(styleProvider.getInjectionStyle(injection));
            injection.getSvgEdgeInfo().ifPresent(sei ->
                sei.edgeInfo().setStyleClassesAB(styleProvider::getEdgeInfoStyleClasses));
        });

        graph.getBranchEdgeStream().forEach(edge -> {
            edge.setStyleClasses(styleProvider.getBranchEdgeStyleClasses(edge));
            edge.setEdgeStyleInfo1(new EdgeStyleInfo(
                styleProvider.getSideEdgeStyleClasses(edge, BranchEdge.Side.ONE),
                styleProvider.getSideEdgeStyle(edge, BranchEdge.Side.ONE),
                styleProvider.getHighlightSideEdgeStyleClasses(edge, BranchEdge.Side.ONE)));
            edge.setEdgeStyleInfo2(new EdgeStyleInfo(
                styleProvider.getSideEdgeStyleClasses(edge, BranchEdge.Side.TWO),
                styleProvider.getSideEdgeStyle(edge, BranchEdge.Side.TWO),
                styleProvider.getHighlightSideEdgeStyleClasses(edge, BranchEdge.Side.TWO)));
            edge.getSvgEdgeInfo(BranchEdge.Side.ONE).ifPresent(sei ->
                sei.edgeInfo().setStyleClassesAB(styleProvider::getEdgeInfoStyleClasses));
            edge.getSvgEdgeInfo(BranchEdge.Side.TWO).ifPresent(sei ->
                sei.edgeInfo().setStyleClassesAB(styleProvider::getEdgeInfoStyleClasses));
            edge.getSvgEdgeInfoMiddle().ifPresent(sei ->
                sei.edgeInfo().setStyleClassesAB(styleProvider::getEdgeInfoStyleClasses));
        });

        graph.getThreeWtEdgesStream().forEach(edge -> {
            edge.setEdgeStyleInfo(new EdgeStyleInfo(
                    styleProvider.getThreeWtEdgeStyleClasses(edge),
                    styleProvider.getThreeWtEdgeStyle(edge),
                    styleProvider.getHighlightThreeWtEdgStyleClasses(edge)));
            edge.getSvgEdgeInfo().ifPresent(sei ->
                sei.edgeInfo().setStyleClassesAB(styleProvider::getEdgeInfoStyleClasses));
        });

        graph.setUnknownBusStyleClasses(styleProvider.getBusNodeStyleClasses(BusNode.UNKNOWN));
        graph.setUnknownBusStyle(styleProvider.getBusNodeStyle(BusNode.UNKNOWN));

        graph.setCssUrls(styleProvider.getCssUrls());
        graph.setCssFilenames(styleProvider.getCssFilenames());

        graph.setStyleApplied();
    }
}
