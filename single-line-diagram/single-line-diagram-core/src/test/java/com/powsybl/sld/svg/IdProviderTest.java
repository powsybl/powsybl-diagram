/*
 * Copyright (c) 2026, RTE (https://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.sld.svg;

import com.powsybl.diagram.test.Networks;
import com.powsybl.sld.builders.NetworkGraphBuilder;
import com.powsybl.sld.builders.RawGraphBuilder;
import com.powsybl.sld.builders.SubstationRawBuilder;
import com.powsybl.sld.builders.VoltageLevelRawBuilder;
import com.powsybl.sld.builders.ZoneRawBuilder;
import com.powsybl.sld.iidm.AbstractTestCaseIidm;
import com.powsybl.sld.layout.SmartVoltageLevelLayoutFactory;
import com.powsybl.sld.model.cells.InternCell;
import com.powsybl.sld.model.coordinate.Orientation;
import com.powsybl.sld.model.graphs.SubstationGraph;
import com.powsybl.sld.model.graphs.VoltageLevelGraph;
import com.powsybl.sld.model.graphs.VoltageLevelInfos;
import com.powsybl.sld.model.nodes.BusNode;
import com.powsybl.sld.model.nodes.Edge;
import com.powsybl.sld.model.nodes.EquipmentNode;
import com.powsybl.sld.model.nodes.FeederNode;
import com.powsybl.sld.model.nodes.FeederType;
import com.powsybl.sld.model.nodes.GroundDisconnectionNode;
import com.powsybl.sld.model.nodes.Internal2WTNode;
import com.powsybl.sld.model.nodes.Middle2WTNode;
import com.powsybl.sld.model.nodes.Node;
import com.powsybl.sld.model.nodes.TeePointNode;
import com.powsybl.sld.model.nodes.feeders.BaseFeeder;
import com.powsybl.sld.svg.styles.StyleProvider;
import com.powsybl.sld.svg.styles.iidm.TopologicalStyleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Nicolas Rol {@literal <nicolas.rol at rte-france.com>}
 */
class IdProviderTest extends AbstractTestCaseIidm {

    VoltageLevelGraph g;
    LabelProvider labelProvider;
    StyleProvider styleProvider;
    SVGLegendWriter svgLegendWriter;

    @Override
    @BeforeEach
    public void setUp() throws IOException {
        network = Networks.createNetworkWithTieLineInVoltageLevel();
        graphBuilder = new NetworkGraphBuilder(network);
        // build graph
        g = graphBuilder.buildVoltageLevelGraph("VL1");

        // Run layout
        new SmartVoltageLevelLayoutFactory(network).create(g).run(layoutParameters);

        // Providers
        labelProvider = new DefaultLabelProvider(network, componentLibrary, layoutParameters, svgParameters);
        styleProvider = new TopologicalStyleProvider(network);
        svgLegendWriter = new DefaultSVGLegendWriter(network, svgParameters);
    }

    @Test
    void testLegacyIdProvider() {
        graphBuilder = new NetworkGraphBuilder(network, layoutParameters, new LegacyIdProvider(svgParameters.getPrefixId()));
        g = graphBuilder.buildVoltageLevelGraph("VL1");
        new SmartVoltageLevelLayoutFactory(network).create(g).run(layoutParameters);

        // write SVG and compare to reference
        assertEquals(toString("/TestLegacyIdProvider.svg"), toSVG(g, "/TestLegacyIdProvider.svg", componentLibrary,
            layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter));

        assertEquals(toString("/TestLegacyIdProvider.json"), toMetadata(g, "/TestLegacyIdProvider.json",
            componentLibrary, layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter));
    }

    @Test
    void testGraphRenderingAppliesSvgPrefixWithLegacyBuilder() {
        svgParameters.setPrefixId("prefix");
        VoltageLevelGraph explicitlyPrefixedGraph = new NetworkGraphBuilder(network, layoutParameters,
                new IntIdProvider(svgParameters.getPrefixId())).buildVoltageLevelGraph("VL1");
        new SmartVoltageLevelLayoutFactory(network).create(explicitlyPrefixedGraph).run(layoutParameters);
        String explicitlyPrefixedSvg = toSVG(explicitlyPrefixedGraph, "/explicitlyPrefixed.svg", componentLibrary,
                layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter);
        assertTrue(explicitlyPrefixedSvg.contains("id=\"prefix0\""));

        VoltageLevelGraph legacyGraph = new NetworkGraphBuilder(network, layoutParameters).buildVoltageLevelGraph("VL1");
        assertEquals(IntIdProvider.class, legacyGraph.getIdProvider().getClass());
        new SmartVoltageLevelLayoutFactory(network).create(legacyGraph).run(layoutParameters);
        String legacySvg = toSVG(legacyGraph, "/legacyPrefix.svg", componentLibrary,
                layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter);
        assertTrue(legacySvg.contains("id=\"prefix0\""),
                "Rendering a graph built with the existing constructor should apply SvgParameters.prefixId");
    }

    @Test
    void testDefaultIdProvider() {
        graphBuilder = new NetworkGraphBuilder(network, layoutParameters);
        g = graphBuilder.buildVoltageLevelGraph("VL1");
        assertEquals(IntIdProvider.class, g.getIdProvider().getClass());
        new SmartVoltageLevelLayoutFactory(network).create(g).run(layoutParameters);

        // write SVG and compare to reference
        assertEquals(toString("/TestDefaultIdProvider.svg"), toSVG(g, "/TestDefaultIdProvider.svg", componentLibrary,
            layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter));

        assertEquals(toString("/TestDefaultIdProvider.json"), toMetadata(g, "/TestDefaultIdProvider.json",
            componentLibrary, layoutParameters, svgParameters, labelProvider, styleProvider, svgLegendWriter));
    }

    @Test
    void testIntIdProviderCreatesDistinctIdsRegardlessOfKeys() {
        IntIdProvider intIdProvider = new IntIdProvider(svgParameters.getPrefixId());

        String equipmentId = intIdProvider.createSvgId("ALDJF_subType_AER");
        String equipmentSubtype = intIdProvider.createSvgId("ALDJF", "AER");

        assertNotEquals(equipmentId, equipmentSubtype);
        assertNotEquals(equipmentId, intIdProvider.createSvgId("ALDJF_subType_AER"));
        assertNotEquals(equipmentSubtype, intIdProvider.createSvgId("ALDJF", "AER"));
    }

    @Test
    void testLegacyIdProviderKeepsTypedKeysStable() {
        LegacyIdProvider legacyIdProvider = new LegacyIdProvider(svgParameters.getPrefixId());

        String equipmentId = legacyIdProvider.createSvgId("ALDJF_subType_AER");
        String equipmentSubtype = legacyIdProvider.createSvgId("ALDJF", "AER");

        assertEquals(equipmentId, legacyIdProvider.createSvgId("ALDJF_subType_AER"));
        assertEquals(equipmentSubtype, legacyIdProvider.createSvgId("ALDJF", "AER"));
    }

    @Test
    void testDefaultConstructorsUseIntegerIds() {
        BusNode bus1 = new BusNode("BUS1", "BUS1", false);
        BusNode bus2 = new BusNode("BUS2", "BUS2", false);

        assertEquals("0", bus1.getSvgId());
        assertEquals("0", bus2.getSvgId());
        assertNotEquals("0", bus1.getBusInfoSvgId());

        Edge edge = new Edge(bus1, bus2);
        assertEquals("0", edge.getSvgId());
        LegacyIdProvider legacyIdProvider = new LegacyIdProvider("");
        Edge edgeInContainer = new Edge(bus1, bus2, legacyIdProvider, "VL");
        assertEquals(legacyIdProvider.createSvgId("VL", "BUS1", "BUS2"), edgeInContainer.getSvgId());

        EquipmentNode equipment = new EquipmentNode(Node.NodeType.INTERNAL, "EQUIPMENT", "Equipment",
                "EQUIPMENT", "TEST", false);
        assertEquals("0", equipment.getSvgId());
        FeederNode feeder = new FeederNode("FEEDER", "Feeder", "FEEDER", "TEST", false,
                new BaseFeeder(FeederType.INJECTION), Orientation.RIGHT);
        assertEquals("0", feeder.getSvgId());
        GroundDisconnectionNode ground = new GroundDisconnectionNode("GROUND", "Ground", false, "GROUND_DISCONNECTION");
        assertEquals("0", ground.getSvgId());
        Internal2WTNode transformer = new Internal2WTNode("2WT", "2WT", "2WT", "TWO_WINDINGS_TRANSFORMER");
        assertEquals("0", transformer.getSvgId());
        TeePointNode teePoint = new TeePointNode("TEE", "Tee", "TEE");
        assertEquals("0", teePoint.getSvgId());

        VoltageLevelInfos infos = new VoltageLevelInfos("VL", "VL", 400);
        Middle2WTNode middleTransformer = new Middle2WTNode("MIDDLE", "Middle", infos, infos, "TWO_WINDINGS_TRANSFORMER");
        assertEquals("0", middleTransformer.getSvgId());
    }

    @Test
    void testDefaultCellConstructorUsesIntegerId() {
        BusNode bus1 = new BusNode("BUS1", "BUS1", false);
        BusNode bus2 = new BusNode("BUS2", "BUS2", false);

        InternCell cell = new InternCell(0, List.of(bus1, bus2));

        assertEquals("0", cell.getSvgId());
    }

    @Test
    void testDefaultRawBuildersUseIntegerProvider() {
        VoltageLevelInfos infos = new VoltageLevelInfos("VL", "VL", 400);
        ZoneRawBuilder zoneBuilder = new ZoneRawBuilder(List.of("S1"));
        SubstationRawBuilder substationBuilder = new SubstationRawBuilder("S1", null);
        VoltageLevelRawBuilder voltageLevelBuilder = new VoltageLevelRawBuilder(infos, null, id -> infos);
        VoltageLevelRawBuilder rawGraphVoltageLevelBuilder = new RawGraphBuilder().createVoltageLevelBuilder(infos, null);

        assertEquals(IntIdProvider.class, zoneBuilder.getGraph().getIdProvider().getClass());
        assertEquals(IntIdProvider.class, substationBuilder.getGraph().getIdProvider().getClass());
        assertEquals(IntIdProvider.class, voltageLevelBuilder.getGraph().getIdProvider().getClass());
        assertEquals(IntIdProvider.class, rawGraphVoltageLevelBuilder.getGraph().getIdProvider().getClass());
        assertEquals(IntIdProvider.class, SubstationGraph.create("S1").getIdProvider().getClass());
        assertEquals(IntIdProvider.class, new VoltageLevelGraph(infos, null).getIdProvider().getClass());
    }
}
