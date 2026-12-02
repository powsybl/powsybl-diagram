/**
 * Copyright (c) 2022, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.nad.svg;

import com.powsybl.iidm.network.Battery;
import com.powsybl.iidm.network.Line;
import com.powsybl.iidm.network.Load;
import com.powsybl.iidm.network.LoadType;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.ShuntCompensator;
import com.powsybl.iidm.network.Substation;
import com.powsybl.iidm.network.TopologyKind;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.iidm.network.test.FourSubstationsNodeBreakerFactory;
import com.powsybl.nad.AbstractTest;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.svg.iidm.DefaultLabelProvider;
import com.powsybl.nad.svg.iidm.TopologicalStyleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * @author Florian Dupuy {@literal <florian.dupuy at rte-france.com>}
 */
class FourSubstationsNetworkTest extends AbstractTest {

    private EdgeInfoEnum externalInfo;

    @BeforeEach
    void setup() {
        setLayoutParameters(new LayoutParameters()
                .setInjectionsAdded(true));
        setSvgParameters(new SvgParameters()
                .setSvgWidthAndHeightAdded(true)
                .setFixedScale(0.5));
        externalInfo = EdgeInfoEnum.ACTIVE_POWER;
    }

    @Override
    protected StyleProvider getStyleProvider(Network network) {
        return new TopologicalStyleProvider(network);
    }

    @Override
    protected LabelProvider getLabelProvider(Network network) {
        return new DefaultLabelProvider.Builder()
            .setInfoSideExternal(externalInfo)
            .setInfoSideInternal(EdgeInfoEnum.EMPTY)
            .setInfoMiddleSide1(EdgeInfoEnum.EMPTY)
            .setInfoMiddleSide2(EdgeInfoEnum.EMPTY)
            .build(network, getSvgParameters());
    }

    @Test
    void test() {
        Network network = createNetwork();

        assertSvgEquals("/four_substations.svg", network);
    }

    @Test
    void testLabelsOnEdges() {
        Network network = createNetwork();
        externalInfo = EdgeInfoEnum.NAME;
        assertSvgEquals("/four_substations_labels_on_edge.svg", network);
    }

    private Network createNetwork() {
        Network network = FourSubstationsNodeBreakerFactory.create();

        // Open the coupler to get a two-nodes voltage level
        network.getSwitch("S1VL2_COUPLER").setOpen(true);

        // Add shunt capacitor
        VoltageLevel s1vl2 = network.getVoltageLevel("S1VL2");
        s1vl2.getNodeBreakerView().newDisconnector().setId("S1VL2_BBS1_SCC_DISCONNECTOR").setOpen(true).setNode1(0).setNode2(24).add();
        s1vl2.getNodeBreakerView().newBreaker().setId("S1VL2_BBS1_SCC_BREAKER").setOpen(false).setNode1(24).setNode2(25).add();
        ShuntCompensator shuntCapacitor = s1vl2.newShuntCompensator()
            .setId("SHUNT_CAPACITOR")
            .setNode(25)
            .setSectionCount(1)
            .newLinearModel()
            .setMaximumSectionCount(1)
            .setBPerSection(0.032)
            .add()
            .add();
        shuntCapacitor.getTerminal().setQ(1920.0).setP(0.);

        // Add battery
        VoltageLevel s1vl1 = network.getVoltageLevel("S1VL1");
        s1vl1.getNodeBreakerView().newDisconnector().setId("S1VL1_BATTERY_DISCONNECTOR").setNode1(0).setNode2(5).add();
        s1vl1.getNodeBreakerView().newBreaker().setId("S1VL1_BATTERY_BREAKER").setNode1(5).setNode2(6).add();
        Battery battery = s1vl1.newBattery()
            .setId("BATTERY")
            .setNode(6)
            .setTargetP(50.)
            .setTargetQ(2.)
            .setMinP(-5)
            .setMaxP(60)
            .add();
        battery.getTerminal().setP(15.);

        // Override NaN value on shunt
        network.getShuntCompensator("SHUNT").getTerminal().setP(0.);

        return network;
    }

    @Test
    void testLoopEdge() {
        Network network = createNetwork();
        addSusbstationWithLoopEdge(network);

        assertSvgEquals("/five_substations.svg", network);
    }

    private void addSusbstationWithLoopEdge(Network network) {
        // add substation S5
        Substation s5 = network.newSubstation().setId("S5").add();
        // add voltage level to S5
        VoltageLevel s5vl1 = s5.newVoltageLevel().setId("S5VL1").setNominalV(225.0).setLowVoltageLimit(220.0)
                               .setHighVoltageLimit(240.0).setTopologyKind(TopologyKind.NODE_BREAKER).add();
        // add busbars to S5
        s5vl1.getNodeBreakerView().newBusbarSection().setId("S5VL1_BBS1").setName("S5VL1_BBS1").setNode(0).add();
        s5vl1.getNodeBreakerView().newBusbarSection().setId("S5VL1_BBS2").setName("S5VL1_BBS2").setNode(1).add();
        // add couplers
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS1_COUPLER_DISCONNECTOR").setNode1(0).setNode2(26).setOpen(false).add();
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS2_COUPLER_DISCONNECTOR").setNode1(0).setNode2(27).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S5VL1_COUPLER").setNode1(26).setNode2(27).setOpen(true).add();
        // add line between S1 and S5
        VoltageLevel s1vl1 = network.getVoltageLevel("S1VL1");
        s1vl1.getNodeBreakerView().newDisconnector().setId("S1VL1_BBS1_LINES1S5_DISCONNECTOR").setNode1(0).setNode2(28).setOpen(false).add();
        s1vl1.getNodeBreakerView().newBreaker().setId("S1VL1_BBS1_LINES1S5_BREAKER").setNode1(28).setNode2(29).setOpen(false).add();
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS1_LINES1S5_DISCONNECTOR").setNode1(0).setNode2(30).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S5VL1_BBS1_LINES1S5_BREAKER").setNode1(30).setNode2(31).setOpen(false).add();
        createLine(network, "LINE_S1S5", "S1VL1", "S5VL1", 29, 31);
        // add line between S5 and S5
        s5vl1.getNodeBreakerView().newDisconnector().setId("S1VL1_BBS1_LINES1S1_DISCONNECTOR").setNode1(0).setNode2(32).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S1VL1_BBS1_LINES1S1_BREAKER").setNode1(32).setNode2(33).setOpen(false).add();
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS2_LINES1S1_DISCONNECTOR").setNode1(1).setNode2(34).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S5VL1_BBS2_LINES1S1_BREAKER").setNode1(34).setNode2(35).setOpen(false).add();
        createLine(network, "LINE_S5S5", "S5VL1", "S5VL1", 33, 35);
        // add loads to S5
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS1_LD1_DISCONNECTOR").setNode1(0).setNode2(36).setOpen(true).add();
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS2_LD1_DISCONNECTOR").setNode1(1).setNode2(36).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S5VL1_BBS2_LD1_BREAKER").setNode1(36).setNode2(37).setOpen(false).add();
        Load load1 = s5vl1.newLoad().setId("S5VL1_LOAD1").setLoadType(LoadType.UNDEFINED).setP0(80).setQ0(10).setNode(37).add();
        load1.getTerminal().setP(80.0).setQ(10.0);
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS1_LD2_DISCONNECTOR").setNode1(0).setNode2(38).setOpen(true).add();
        s5vl1.getNodeBreakerView().newDisconnector().setId("S5VL1_BBS2_LD2_DISCONNECTOR").setNode1(1).setNode2(38).setOpen(false).add();
        s5vl1.getNodeBreakerView().newBreaker().setId("S5VL1_BBS2_LD2_BREAKER").setNode1(38).setNode2(39).setOpen(false).add();
        Load load2 = s5vl1.newLoad().setId("S5VL1_LOAD2").setLoadType(LoadType.UNDEFINED).setP0(80).setQ0(10).setNode(39).add();
        load2.getTerminal().setP(80.0).setQ(10.0);
    }

    private void createLine(Network network, String id, String vl1, String vl2, int node1, int node2) {
        Line line = network.newLine()
                .setId(id)
                .setR(0.009999999)
                .setX(13.100000024)
                .setG1(0.0)
                .setB1(0.0)
                .setG2(0.0)
                .setB2(0.0)
                .setNode1(node1)
                .setVoltageLevel1(vl1)
                .setNode2(node2)
                .setVoltageLevel2(vl2)
                .add();
        line.getTerminal1().setP(240.0036).setQ(2.1751);
        line.getTerminal2().setP(-240.0).setQ(2.5415);
        line.getOrCreateSelectedOperationalLimitsGroup1().newCurrentLimits()
                .setPermanentLimit(931.0)
                .add();
        line.getOrCreateSelectedOperationalLimitsGroup2().newCurrentLimits()
                .setPermanentLimit(931.0)
                .beginTemporaryLimit()
                .setName("IST")
                .setValue(1640.0)
                .setFictitious(true)
                .setAcceptableDuration(Integer.MAX_VALUE)
                .endTemporaryLimit()
                .beginTemporaryLimit()
                .setName("LD71")
                .setValue(Double.MAX_VALUE)
                .setAcceptableDuration(60)
                .endTemporaryLimit()
                .add();
    }
}
