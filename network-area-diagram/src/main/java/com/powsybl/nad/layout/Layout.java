/**
 * Copyright (c) 2021, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.nad.layout;

import com.powsybl.nad.model.Graph;
import com.powsybl.nad.model.Point;

import java.util.Map;

/**
 * Defines an algorithm for computing and assigning positions to the nodes of a {@link Graph}.
 * <p>
 * Implementations assign coordinates to nodes, while respecting optional constraints,
 * such as initial starting position for movable nodes and fixed position for nodes or text nodes.
 * </p>
 * @see Graph
 * @see LayoutParameters
 *
 * @author Florian Dupuy {@literal <florian.dupuy at rte-france.com>}
 */
public interface Layout {

    /**
     * Runs the layout algorithm on a given graph, computing and assigning the position to the graph nodes.
     *
     * @param graph the graph; must not be {@code null}
     * @param layoutParameters the configuration parameters for the layout; must not be {@code null}
     * @throws com.powsybl.commons.PowsyblException if a node is specified as both movable and fixed
     * (belonging to both {@link #getMovableNodesInitialPositions() movable nodes initial positions} and {@link #getFixedNodesPositions() fixed nodes positions})
     */
    void run(Graph graph, LayoutParameters layoutParameters);

    /**
     * Sets the initial position of nodes that the layout algorithm is allowed to move.
     * <p>
     * Nodes must not also be present in {@link #getFixedNodesPositions() fixed nodes positions};
     * otherwise, {@link #run(Graph, LayoutParameters)} will throw a {@link com.powsybl.commons.PowsyblException}.
     * </p>
     *
     * @param movableNodesInitialPositions a map associating equipment id of nodes to their initial position; must not be {@code null}
     * @throws com.powsybl.commons.PowsyblException if the layout implementation does not support movable nodes
     */
    void setMovableNodesInitialPositions(Map<String, Point> movableNodesInitialPositions);

    /**
     * Sets the position of nodes that the layout algorithm is not allowed to move.
     * <p>
     * Nodes must not also be present in {@link #getMovableNodesInitialPositions() movable nodes initial positions};
     * otherwise, {@link #run(Graph, LayoutParameters)} will throw a {@link com.powsybl.commons.PowsyblException}.
     * </p>
     *
     * @param fixedNodesPositions a map associating equipment id of nodes to their position; must not be {@code null}
     */
    void setFixedNodesPositions(Map<String, Point> fixedNodesPositions);

    /**
     * Returns the initial position configured for nodes that the layout can move.
     *
     * @return a map associating equipment id of nodes to their initial position, or an empty map if none have been set
     */
    Map<String, Point> getMovableNodesInitialPositions();

    /**
     * Returns the position of nodes that the layout cannot move.
     *
     * @return a map associating equipment id of nodes with their position, or an empty map if none have been set
     */
    Map<String, Point> getFixedNodesPositions();

    /**
     * Sets the position of a text node that the layout cannot change.
     *
     * @param voltageLevelId the id of the voltage level associated to the text node; must not be {@code null}
     * @param topLeft the position of the top left corner of the text node; must not be {@code null}
     * @param edgeConnection the position where the text edge is connected to the text node; must not be {@code null}
     */
    void setTextNodeFixedPosition(String voltageLevelId, Point topLeft, Point edgeConnection);
}
