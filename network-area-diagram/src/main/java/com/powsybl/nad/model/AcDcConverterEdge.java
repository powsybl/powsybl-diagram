/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.model;

import com.powsybl.nad.build.iidm.IdProvider;
import com.powsybl.nad.svg.EdgeInfo;
import com.powsybl.nad.svg.SvgEdgeInfo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * An edge between an AC-DC converter and a VoltageLevel or a DcStation
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
public class AcDcConverterEdge extends AbstractEdge {

    public enum Side {
        DC_ONE, DC_TWO, AC_ONE, AC_TWO;

        public boolean isAc() {
            return this == AC_ONE || this == AC_TWO;
        }
    }

    public static final String AC_DC_CONVERTER_EDGE = "AcDcConverterEdge";

    private final Side side;
    private List<Point> points = Collections.emptyList();
    private final boolean visible;

    // TODO in a future PR : apply the style provider to AcDcConverterEdges
    private final EdgeStyleInfo edgeStyleInfo = new EdgeStyleInfo(Collections.emptyList(), null);

    public AcDcConverterEdge(IdProvider idProvider, String equipmentId, String converterName, Side side, boolean visible) {
        super(idProvider.createSvgId(equipmentId), equipmentId, converterName, AC_DC_CONVERTER_EDGE);
        this.side = side;
        this.visible = visible;
    }

    // Package-private constructor used to create fake edge between a DcStationNode and a VoltageLevelNode during the layout algorithm.
    AcDcConverterEdge(String svgId, String equipmentId) {
        super(svgId, equipmentId, equipmentId, AC_DC_CONVERTER_EDGE);
        this.side = Side.DC_ONE;
        this.visible = true;
    }

    public void setPoints(Point point1, Point point2) {
        this.points = Arrays.asList(point1, point2);
    }

    public List<Point> getPoints() {
        return Collections.unmodifiableList(points);
    }

    public boolean isVisible() {
        return visible;
    }

    public Side getSide() {
        return side;
    }

    public EdgeStyleInfo getEdgeStyleInfo() {
        return edgeStyleInfo;
    }
}
