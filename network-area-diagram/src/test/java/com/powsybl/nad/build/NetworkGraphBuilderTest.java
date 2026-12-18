/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.build;

import com.powsybl.commons.PowsyblException;
import com.powsybl.iidm.network.AcDcConverter;
import com.powsybl.iidm.network.DcStation;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.TopologyKind;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.nad.AbstractTest;
import com.powsybl.nad.build.iidm.NetworkGraphBuilder;
import com.powsybl.nad.build.iidm.VoltageLevelFilter;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.model.Graph;
import com.powsybl.nad.svg.LabelProvider;
import com.powsybl.nad.svg.StyleProvider;
import com.powsybl.nad.svg.SvgParameters;
import com.powsybl.nad.svg.iidm.DefaultLabelProvider;
import com.powsybl.nad.svg.iidm.NominalVoltageStyleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
class NetworkGraphBuilderTest extends AbstractTest {

    @BeforeEach
    void setup() {
        setLayoutParameters(new LayoutParameters());
        setSvgParameters(new SvgParameters()
            .setSvgWidthAndHeightAdded(true)
            .setFixedWidth(800));
    }

    @Override
    protected StyleProvider getStyleProvider(Network network) {
        return new NominalVoltageStyleProvider(network);
    }

    @Override
    protected LabelProvider getLabelProvider(Network network) {
        return new DefaultLabelProvider(network, getSvgParameters());
    }

    @Test
    void testExceptionIsRaisedIfADcNodeDoesNotHaveADcStation() {
        // A DC node without a DC station raises an exception
        Network network = Network.create("no-dc-station", "test");
        network.newDcNode()
            .setId("dcNode1")
            .setNominalV(500)
            .add();
        NetworkGraphBuilder graphBuilder = new NetworkGraphBuilder(network, getLayoutParameters());

        PowsyblException e = assertThrows(PowsyblException.class, graphBuilder::buildGraph);
        assertEquals("The following DC nodes do not have a DC station: [dcNode1]", e.getMessage());
    }

    @Test
    void testExceptionIsRaisedIfAConverterIsConnectedToTwoDcStations() {
        // An AC-DC converter whose DC terminals are in two different DC stations raises an exception
        Network network = Network.create("converter-two-dc-stations", "test");
        network.newDcStation()
            .setId("dcStation1")
            .add()
            .newDcNode()
            .setId("dcNode1")
            .setNominalV(500)
            .add();
        network.newDcStation()
            .setId("dcStation2")
            .add()
            .newDcNode()
            .setId("dcNode2")
            .setNominalV(500)
            .add();
        VoltageLevel vl = network.newVoltageLevel()
            .setId("vl1")
            .setNominalV(300)
            .setTopologyKind(TopologyKind.BUS_BREAKER)
            .add();
        vl.getBusBreakerView().newBus()
            .setId("b1")
            .add();
        vl.newVoltageSourceConverter()
            .setId("vsc")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();
        NetworkGraphBuilder graphBuilder = new NetworkGraphBuilder(network, getLayoutParameters());

        PowsyblException e = assertThrows(PowsyblException.class, graphBuilder::buildGraph);
        assertEquals("The following AC-DC converters are connected to two different DC stations: [vsc]", e.getMessage());
    }

    @Test
    void testDcStationWithoutNodeIsNotInTheGraph() {
        // A DC station without DC nodes is not represented
        Network network = Network.create("dc-station-no-node", "test");
        network.newDcStation()
            .setId("dcStation")
            .add();
        NetworkGraphBuilder graphBuilder = new NetworkGraphBuilder(network, getLayoutParameters());

        Graph g = graphBuilder.buildGraph();
        assertTrue(g.getVoltageLevelNode("dcStation").isEmpty());
    }

    @Test
    void testDcIsSkippedIfThereIsAVoltageLevelFilter() {
        // DC networks are not represented if the VoltageLevelFilter is not NO_FILTER.
        Network network = Network.create("dc-skipped", "test");
        DcStation station = network.newDcStation()
            .setId("dcStation")
            .add();
        station.newDcNode()
            .setId("dcNode1")
            .setNominalV(500)
            .add();
        network.newVoltageLevel()
            .setId("VL1")
            .setNominalV(380)
            .setTopologyKind(TopologyKind.BUS_BREAKER)
            .add();

        NetworkGraphBuilder graphBuilder = new NetworkGraphBuilder(network,VoltageLevelFilter.createVoltageLevelDepthFilter(network,"VL1",5),  getLayoutParameters());
        Graph g = graphBuilder.buildGraph();

        assertTrue(g.getVoltageLevelNode("VL1").isPresent());
        assertTrue(g.getVoltageLevelNode("dcStation").isEmpty());
    }
}
