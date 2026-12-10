/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.svg;

import com.powsybl.iidm.network.LoadType;
import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.NetworkFactory;
import com.powsybl.iidm.network.Substation;
import com.powsybl.iidm.network.TopologyKind;
import com.powsybl.iidm.network.VoltageLevel;
import com.powsybl.nad.AbstractTest;
import com.powsybl.nad.layout.LayoutParameters;
import com.powsybl.nad.svg.iidm.DefaultLabelProvider;
import com.powsybl.nad.svg.iidm.TopologicalStyleProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InjectionsTest extends AbstractTest {

    @BeforeEach
    void setup() {
        setLayoutParameters(new LayoutParameters()
                .setInjectionsAdded(true));
        setSvgParameters(new SvgParameters());
    }

    @Override
    protected StyleProvider getStyleProvider(Network network) {
        return new TopologicalStyleProvider(network);
    }

    @Override
    protected LabelProvider getLabelProvider(Network network) {
        return new DefaultLabelProvider(network, getSvgParameters());
    }

    @Test
    void testNodeWithLoopEdge() {
        Network network = createNetwork();

        assertSvgEquals("/nad_injections_loop.svg", network);
    }

    private Network createNetwork() {
        Network network = NetworkFactory.findDefault().createNetwork("networkWithInjections", "test");

        // add substation S1
        Substation s1 = network.newSubstation().setId("S1").add();
        VoltageLevel s1vl1 = s1.newVoltageLevel().setId("S1VL1").setNominalV(225.0).setTopologyKind(TopologyKind.NODE_BREAKER).add();
        s1vl1.getNodeBreakerView().newBusbarSection().setId("S1VL1_BBS1").setName("S1VL1_BBS1").setNode(0).add();
        // add substation S2
        Substation s2 = network.newSubstation().setId("S2").add();
        VoltageLevel s2vl1 = s2.newVoltageLevel().setId("S2VL1").setNominalV(225.0).setTopologyKind(TopologyKind.NODE_BREAKER).add();
        s2vl1.getNodeBreakerView().newBusbarSection().setId("S2VL1_BBS1").setName("S2VL1_BBS1").setNode(0).add();
        s2vl1.getNodeBreakerView().newBusbarSection().setId("S2VL1_BBS2").setName("S2VL1_BBS2").setNode(1).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS1_COUPLER_DISCONNECTOR").setNode1(0).setNode2(3).setOpen(false).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS2_COUPLER_DISCONNECTOR").setNode1(0).setNode2(4).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S2VL1_COUPLER").setNode1(3).setNode2(4).setOpen(true).add();
        // add loads
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS1_LD1_DISCONNECTOR").setNode1(0).setNode2(5).setOpen(true).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS2_LD1_DISCONNECTOR").setNode1(1).setNode2(5).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S2VL1_BBS2_LD1_BREAKER").setNode1(5).setNode2(6).setOpen(false).add();
        s2vl1.newLoad().setId("S2VL1_LOAD1").setLoadType(LoadType.UNDEFINED).setP0(80).setQ0(10).setNode(6).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS1_LD2_DISCONNECTOR").setNode1(0).setNode2(7).setOpen(true).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS2_LD2_DISCONNECTOR").setNode1(1).setNode2(7).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S2VL1_BBS2_LD2_BREAKER").setNode1(7).setNode2(8).setOpen(false).add();
        s2vl1.newLoad().setId("S2VL1_LOAD2").setLoadType(LoadType.UNDEFINED).setP0(80).setQ0(10).setNode(8).add();
        // add lines
        s1vl1.getNodeBreakerView().newDisconnector().setId("S1VL1_BBS1_LINES1S2_DISCONNECTOR").setNode1(0).setNode2(9).setOpen(false).add();
        s1vl1.getNodeBreakerView().newBreaker().setId("S1VL1_BBS1_LINES1S2_BREAKER").setNode1(9).setNode2(10).setOpen(false).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS1_LINES1S2_DISCONNECTOR").setNode1(0).setNode2(11).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S2VL1_BBS1_LINES1S2_BREAKER").setNode1(11).setNode2(12).setOpen(false).add();
        network.newLine().setId("LINE_S1S2").setR(0.009999999).setX(13.100000024).setNode1(9).setVoltageLevel1("S1VL1").setNode2(11).setVoltageLevel2("S2VL1").add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S1VL1_BBS1_LINES1S1_DISCONNECTOR").setNode1(0).setNode2(12).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S1VL1_BBS1_LINES1S1_BREAKER").setNode1(12).setNode2(13).setOpen(false).add();
        s2vl1.getNodeBreakerView().newDisconnector().setId("S2VL1_BBS2_LINES1S1_DISCONNECTOR").setNode1(1).setNode2(14).setOpen(false).add();
        s2vl1.getNodeBreakerView().newBreaker().setId("S2VL1_BBS2_LINES1S1_BREAKER").setNode1(14).setNode2(15).setOpen(false).add();
        network.newLine().setId("LINE_S2S2").setR(0.009999999).setX(13.100000024).setNode1(13).setVoltageLevel1("S2VL1").setNode2(15).setVoltageLevel2("S2VL1").add();

        return network;
    }
}
