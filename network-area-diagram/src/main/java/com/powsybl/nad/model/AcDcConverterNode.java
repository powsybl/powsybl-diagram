/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.model;

import com.powsybl.nad.build.iidm.IdProvider;

import java.util.Collections;
import java.util.List;

/**
 * A node to represent an AC-DC converter
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
public class AcDcConverterNode extends AbstractNode {

    /** Side length of the square box representing the converter */
    public static final double BOX_SIZE = 50;

    private List<String> styleClasses = Collections.emptyList();

    /** Angle (radians) of the axis going from the AC side to the DC side of the converter */
    private double angle;

    public AcDcConverterNode(IdProvider idProvider, String equipmentId, String nameOrId) {
        super(idProvider.createSvgId(equipmentId), equipmentId, nameOrId, false);
    }

    @Override
    public List<String> getStyleClasses() {
        return styleClasses;
    }

    public void setStyleClasses(List<String> styleClasses) {
        this.styleClasses = styleClasses;
    }

    public double getAngle() {
        return angle;
    }

    public void setAngle(double angle) {
        this.angle = angle;
    }

    /**
     * The box is mirrored when its AC to DC axis points leftwards, so that its symbols are not drawn upside down.
     */
    public boolean isMirrored() {
        return Math.cos(angle) < 0;
    }
}
