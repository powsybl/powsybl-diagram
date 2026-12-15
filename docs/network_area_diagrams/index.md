# Network area diagrams


```{toctree}
---
maxdepth: 2
hidden: true
---

layout/layout.md
labelProvider/labelProvider.md
styleProvider/styleProvider.md
edgeRouting/edgeRouting.md
symbols/symbols.md
```


The powsybl-network-area-diagram artifact provides features to generate concise and customized diagrams of the network:
- Display of the graph whose nodes are the network voltage levels, and whose edges are the lines and transformers between those voltage levels;
- Generation of diagrams of the whole network or of part of the network, given a voltage level and a depth, or a list of voltage levels and a (unique) depth;
- Graph layout default implementation using a basic force layout algorithm, inspired by [springy](https://github.com/dhotson/springy)
- Diagram customization:
    - Possible use of your own graph layout implementation;
    - Possible use of your own label provider to display custom directed values on the graph edges (default label provider displays the active power);
    - Possible use of your own style provider to have a custom style for nodes and edges (default style provider gives the nodes and edges a class corresponding to their voltage level and gives disconnected lines a specific class);
    - Possible use of your own edge routing to have custom edge paths;
    - Possible use of your custom layout parameters and svg rendering parameters.

![nad-example](/_static/img/nad/nad-example.png)

The powsybl-network-area-diagram artifact belongs to the [powsybl-diagram repository](https://github.com/powsybl/powsybl-diagram). Before the 3.0.0 version, it was stored in an [independent repository](https://github.com/powsybl/powsybl-network-area-diagram) (now archived).

```{note}
Representation of AC-DC networks is a **beta feature** under development.
- For DC parts of the network, nodes are the network DC station and edges are the DC lines and AC-DC converters.
- Restricting the diagram generation to a part of the network using DC stations as nodes and a given depth is not supported
- Labels, nodes info and styling options are not applicable to DC parts of the network yet.
```

## Examples

These examples show how to write a network-area diagram into an SVG file.

* Generate a network-area diagram for the network `network`

```java
NetworkAreaDiagram.draw(network, Path.of("/tmp/diagram.svg"));
```

* Generate a network-area diagram for the network `network`, with customized `SvgParameters` and `LayoutParameters`

```java
SvgParameters svgParameters = new SvgParameters().setFixedHeight(1000);
LayoutParameters layoutParameters = new LayoutParameters().setMaxSteps(300);
NadParameters nadParameters = new NadParameters().setSvgParameters(svgParameters).setLayoutParameters(layoutParameters);
NetworkAreaDiagram.draw(network, Path.of("/tmp/diagram2.svg"), nadParameters, VoltageLevelFilter.NO_FILTER);
```