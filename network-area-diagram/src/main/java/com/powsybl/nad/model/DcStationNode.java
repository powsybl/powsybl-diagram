/**
 * Copyright (c) 2026, SuperGrid Institute (https://www.supergrid-institute.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.nad.model;

import com.powsybl.nad.build.iidm.IdProvider;

import java.util.List;

/**
 * A node to represent a DC station
 * @author Baptiste Perreyon {@literal <baptiste.perreyon at supergrid-institute.com>}
 */
public class DcStationNode extends VoltageLevelNode {

    public DcStationNode(IdProvider idProvider, String equipmentId, String nameOrId, boolean fictitious, boolean visible, List<String> legendHeader) {
        super(idProvider.createSvgId(equipmentId), equipmentId, nameOrId, fictitious, visible, idProvider.createSvgId(equipmentId), idProvider.createSvgId(equipmentId), legendHeader, List.of());
    }
}
