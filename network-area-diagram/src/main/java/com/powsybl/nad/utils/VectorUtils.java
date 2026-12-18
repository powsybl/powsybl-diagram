/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.utils;

import com.powsybl.nad.model.Point;

/**
 * Helper methods for vector calculation
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
public final class VectorUtils {

    private VectorUtils() {
    }

    /**
     * Create a unit vector which direction and sense is computed from two points.
     *
     * @param from Point to use as the vector beginning.
     * @param to   Point to use as the vector end.
     * @return The unit vector derived from the two points.
     */
    public static double[] unitVector(Point from, Point to) {
        double distance = from.distance(to);
        return distance == 0 ? new double[] {0, 0} : new double[] {(to.x() - from.x()) / distance, (to.y() - from.y()) / distance};
    }
}
