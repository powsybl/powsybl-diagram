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
- Display of the graph whose nodes are the network voltage levels (for AC parts of the network) and DC stations (for DC parts of the network), and whose edges are the lines and transformers between those voltage levels, the DC lines between those DC stations and the AC-DC converters between voltage levels and DC stations;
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
Representation of AC-DC networks is a **beta feature** under development. At the moment, the following limitations remain:
- It is not possible to represent only a part of the network: VoltageLevelFilter has to be set to `VoltageLevelFilter.NO_FILTER`.
- All DC nodes of a network must be inside a DC station. An error is thrown otherwise.
- Both DC terminals of an AC-DC converter must be in the same DC station. An error is thrown otherwise.
- Labels only include the DC station id. Load flow results are not represented.
- Labels and styling options are not applicable to DC parts of the network.

These limitations could be addressed as the feature is developed.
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