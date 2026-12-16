/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.svg;

import com.powsybl.iidm.network.*;
import com.powsybl.iidm.network.test.DcDetailedNetworkFactory;
import com.powsybl.nad.AbstractTest;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.svg.iidm.DefaultLabelProvider;
import com.powsybl.nad.svg.iidm.NominalVoltageStyleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
public class AcDcNetworkTest extends AbstractTest {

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

    /**
     * @return A network with a VoltageLevel containing one bus and a DC station containing two DC nodes.
     */
    private Network createConverterNetworkBase() {
        Network network = Network.create("AC-DC-converter", "test");
        DcStation dcStation = network.newDcStation()
            .setId("dcStation")
            .add();
        dcStation.newDcNode()
            .setId("dcNode1")
            .setNominalV(500)
            .add();
        dcStation.newDcNode()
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
        return network;
    }

    /**
     * @return A network with two DC stations containing DC node each, connected via a DC line.
     */
    private Network createDcLineNetworkBase() {
        Network network = Network.create("DC-line", "test");
        DcStation dcStation1 = network.newDcStation()
            .setId("dcStation1")
            .add();
        dcStation1.newDcNode()
            .setId("dcNode1")
            .setNominalV(500)
            .add();
        DcStation dcStation2 = network.newDcStation()
            .setId("dcStation2")
            .add();
        dcStation2.newDcNode()
            .setId("dcNode2")
            .setNominalV(500)
            .add();
        network.newDcLine()
            .setId("dcLine1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setR(0.1)
            .add();
        return network;
    }


    @Test
    void testAcDcConverterSimpleConnection() {
        // The voltage level and the DC station are connected via a single converter with one AC terminal
        overrideTestReferences = true;
        Network network = createConverterNetworkBase();
        network.getVoltageLevel("vl1").newVoltageSourceConverter()
            .setId("vsc")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();

        assertSvgEquals("/ac_dc_converter.svg", network);
    }

    @Test
    void testAcDcConverterWithTwoAcTerminalsConnection() {
        // The voltage level and the DC station are connected via a single converter with two AC terminals
        overrideTestReferences = true;
        Network network = createConverterNetworkBase();
        VoltageLevel vl = network.getVoltageLevel("vl1");
        vl.getBusBreakerView().newBus()
            .setId("b2")
            .add();
        vl.newVoltageSourceConverter()
            .setId("vsc")
            .setBus1("b1")
            .setBus2("b2")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();

        assertSvgEquals("/ac_dc_converter_two_ac_terminals.svg", network);
    }

    @Test
    void testAcDcConverterBipoleConnection() {
        // The voltage level and the DC station are connected via two converters (bipole) with one AC terminal each
        overrideTestReferences = true;
        Network network = createConverterNetworkBase();
        network.getDcStation("dcStation").newDcNode()
            .setId("dcNode3")
            .setNominalV(500)
            .add();
        VoltageLevel vl = network.getVoltageLevel("vl1");
        vl.newVoltageSourceConverter()
            .setId("vsc_pos")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();
        vl.newVoltageSourceConverter()
            .setId("vsc_neg")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode3")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();

        assertSvgEquals("/ac_dc_converter_bipole.svg", network);
    }


    @Test
    void testAcDcConverterDoubleBipoleConnection() {
        // The voltage level and the DC station are connected via four converters (a bipole with doubled converters) with one AC terminal each
        overrideTestReferences = true;
        Network network = createConverterNetworkBase();
        network.getDcStation("dcStation").newDcNode()
            .setId("dcNode3")
            .setNominalV(500)
            .add();
        VoltageLevel vl = network.getVoltageLevel("vl1");
        vl.newVoltageSourceConverter()
            .setId("vsc1_pos")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();
        vl.newVoltageSourceConverter()
            .setId("vsc1_neg")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode3")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();

        vl.newVoltageSourceConverter()
            .setId("vsc2_pos")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode2")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();
        vl.newVoltageSourceConverter()
            .setId("vsc2_neg")
            .setBus1("b1")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode3")
            .setControlMode(AcDcConverter.ControlMode.P_PCC)
            .setTargetP(0)
            .setLocalTargetQ(0)
            .add();

        assertSvgEquals("/ac_dc_converter_double_bipole.svg", network);
    }

    @Test
    void testDcLineSimple() {
        // Two DC stations connected via a DC line
        overrideTestReferences = true;
        Network network = createDcLineNetworkBase();
        assertSvgEquals("/dc_line.svg", network);
    }

    @Test
    void testDcLineWithLoop() {
        // Two DC stations connected via a DC line. On of them has two DC buses connected via a DC line too.
        overrideTestReferences = true;
        Network network = createDcLineNetworkBase();
        network.getDcStation("dcStation1").newDcNode()
            .setId("dcNode3")
            .setNominalV(500)
            .add();
        network.newDcLine()
            .setId("dcLine2")
            .setDcNode1("dcNode1")
            .setDcNode2("dcNode3")
            .setR(0.1)
            .add();

        assertSvgEquals("/dc_line_loop.svg", network);
    }


    @Test
    void testHybridAcMtdcNetwork() {
        // A MTDC network with several AC components
        overrideTestReferences = true;
        Network network = DcDetailedNetworkFactory.createThreeTerminalsMixedConverterNetwork();
        assertSvgEquals("/ac_mtdc_three_terminals.svg", network);
    }
}
