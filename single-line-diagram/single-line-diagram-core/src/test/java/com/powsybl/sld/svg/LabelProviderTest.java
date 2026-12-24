/*
 * Copyright (c) 2026, RTE (https://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */

package com.powsybl.sld.svg;

import com.powsybl.iidm.network.Network;
import com.powsybl.sld.iidm.AbstractTestCaseIidm;
import com.powsybl.sld.library.SldComponentTypeName;
import com.powsybl.sld.model.nodes.ConnectivityNode;
import com.powsybl.sld.model.nodes.EquipmentNode;
import com.powsybl.sld.model.nodes.Node;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Samir Romdhani {@literal <samir.romdhani at rte-france.com>}
 */
class LabelProviderTest extends AbstractTestCaseIidm {

    @Override
    public void setUp() throws IOException {
        // to complete if needed
    }

    @Test
    void tooltipReturnsEquipmentNameOrNull() {
        LabelProvider labelProvider = new DefaultLabelProvider(Network.create("empty", ""), componentLibrary, layoutParameters, svgParameters);
        EquipmentNode equipment = new EquipmentNode(Node.NodeType.FEEDER, "load", "load name", "load", SldComponentTypeName.LOAD, false);
        ConnectivityNode connectivity = new ConnectivityNode("cn", SldComponentTypeName.NODE);
        assertEquals("load name", labelProvider.getTooltip(equipment));
        assertNull(labelProvider.getTooltip(connectivity));
    }
}
