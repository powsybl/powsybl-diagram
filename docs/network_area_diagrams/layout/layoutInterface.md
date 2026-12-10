# Layout Interface
[![Javadoc](https://img.shields.io/badge/-javadoc-blue.svg)](https://javadoc.io/doc/com.powsybl/powsybl-diagram/latest/com/powsybl/nad/layout/Layout.html)

The `Layout` interface defines the core contract for positioning elements in a network diagram. While a `Graph` holds the logical topology (nodes and connecting edges), a `Layout` implementation computes coordinates for nodes, needed to render that topology on screen.

## How It Works

Running a layout is a two-step process:

1. **Configure constraints (optional):** Before running the algorithm, you can pin specific nodes to fixed coordinates, provide starting positions for movable nodes, or set text node positions.
2. **Execute the layout:** Calling `run(graph, layoutParameters)` computes the coordinates of the nodes and assigns the position to the graph elements.

```java
// 1. Instantiate a layout algorithm
Layout layout = new CustomLayout();

// 2. Optional: Fix specific nodes positions or set starting coordinates
layout.setMovableNodesInitialPositions(Map.of("VL_2", new Point(300, 400)));
layout.setFixedNodesPositions(Map.of("VL_1", new Point(100, 200)));
layout.setTextNodeFixedPosition("VL_1", new Point(120, 180), new Point(120, 150));

// 3. Compute and apply positions to the graph nodes
layout.run(graph, new LayoutParameters());
```

## Node Positioning Modes

The interface distinguishes between three types of constraints that you can apply to node positions, so that you can balance between automatic arrangement and manual user adjustments:

| Constraint Type | Method | Behavior During `run()` |
| :--- | :--- | :--- |
| **Free nodes** | *(Default)* | Positioned freely by the algorithm. |
| **Movable nodes** | `setMovableNodesInitialPositions` | Starts from the given coordinates, then adjusts as needed. |
| **Fixed nodes** | `setFixedNodesPositions` | Locked at the exact coordinates provided. |
| **Fixed text nodes** | `setTextNodeFixedPosition` | Pins both the text node (`topLeft`) and its connection to the text edge (`edgeConnection`). |

## Implementing a Custom Layout

If you are creating a new layout algorithm, implement the `Layout` interface and follow these conventions:

* **Respect fixed constraints:** Always check `getFixedNodesPositions()` and skip updating coordinates for any node with the equipment ID present in that map.
* **Use initial positions when available:** If your algorithm is iterative, initialize node coordinates from `getMovableNodesInitialPositions()` before starting iterations.
* **Update in place:** Write final node coordinates directly onto the passed `Graph` instance during `run()`.

## Related Components

* **`Graph`:** The data structure containing the nodes updated by the layout.
* **`LayoutParameters`:** Holds [layout configuration options](#layoutParameters) such as number of iterations or text node offsets.