/*
 * Copyright (c) 2026, RTE (https://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.sld.layout;

import com.powsybl.sld.model.graphs.NodeFactory;
import com.powsybl.sld.model.graphs.VoltageLevelGraph;
import com.powsybl.sld.model.graphs.VoltageLevelInfos;
import com.powsybl.sld.model.nodes.BusNode;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Samir Romdhani {@literal <samir.romdhani at rte-france.com>}
 */
class RandomVoltageLevelLayoutFactoryTest {

    private static final double WIDTH = 100;
    private static final double HEIGHT = 80;

    @Test
    void randomLayoutSetGraphCoordinatesAndBusWidth() {
        // Given RandomVoltageLevelLayout
        VoltageLevelGraph graph = new VoltageLevelGraph(new VoltageLevelInfos("vl", "vl", 400), null);
        Layout layout = new RandomVoltageLevelLayout(graph, WIDTH, HEIGHT, new Random(1));
        BusNode bus = NodeFactory.createBusNode(graph, "bus", "bus");
        // When
        layout.run(new LayoutParameters());
        // Then
        assertThat(graph.getWidth()).isEqualTo(WIDTH);
        assertThat(graph.getHeight()).isEqualTo(HEIGHT);
        assertThat(bus.getPxWidth()).isEqualTo(50);
    }
}
