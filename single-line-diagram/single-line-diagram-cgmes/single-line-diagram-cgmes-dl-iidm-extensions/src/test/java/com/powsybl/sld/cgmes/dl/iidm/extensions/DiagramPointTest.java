/*
 * Copyright (c) 2026, RTE (https://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */

package com.powsybl.sld.cgmes.dl.iidm.extensions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Samir Romdhani {@literal <samir.romdhani at rte-france.com>}
 */
class DiagramPointTest {

    @Test
    void testCompareToUseSequence() {
        DiagramPoint point = new DiagramPoint(0, 10, 1);
        DiagramPoint samePoint = new DiagramPoint(15, 10, 1);
        DiagramPoint otherPoint = new DiagramPoint(0, 10, 2);

        assertEquals(point, samePoint);
        assertNotEquals(point, otherPoint);
        assertNotEquals(null, point);

        assertTrue(point.compareTo(otherPoint) < 0);
        assertTrue(otherPoint.compareTo(point) > 0);
        assertEquals(0, point.compareTo(samePoint));
    }
}
