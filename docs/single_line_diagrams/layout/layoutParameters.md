# Layout Parameters

Layout parameters are parameters that are common to all layouts.

The parameters below belong to `com.powsybl.sld.layout.LayoutParameters`, available through
`SldParameters.getLayoutParameters()`. Their effect depends on the layout and on the equipment present in the network.
Distances are in SVG coordinate units, not electrical units. Numeric distances, padding values and component lists
do not have a finite set of possible values.

Most examples use the same node/breaker voltage level, with two busbar rows, an internal coupling,
a stacked load feeder, a generator and a fictitious breaker.
The snake-line and voltage-level padding examples share a second network with two substations:
substation `A` contains two voltage levels (`A400` and `A225`) linked by two transformers `T1` and `T2`,
and substation `B` contains `B225`, linked to `A225` by lines `L1` (routed below the voltage levels) and `L2` (routed above).
The transformer connections are snake lines **inside** substation `A`; lines `L1` and `L2` are snake lines **between** substations.
`busbarsAlignment` uses a small substation with a one-busbar and a three-busbar voltage level,
and `displayTeePointsInVoltageLevels` uses a tee-point network.
Except where noted, each comparison changes only the named parameter from its default.

## Spacing and cell dimensions

### verticalSpaceBus

`verticalSpaceBus`: Vertical distance between adjacent busbar rows. Increasing it separates the rows
without changing the size of the equipment symbols. Default: `25`. Set with `setVerticalSpaceBus(double)`.

| Default: `25` | `60` |
|:---:|:---:|
| ![Busbar rows spaced by 25 units](../../_static/img/sld/layout/layoutParameters/verticalSpaceBus-default.svg){class="forced-white-background" width="300px"} | ![Busbar rows spaced by 60 units](../../_static/img/sld/layout/layoutParameters/verticalSpaceBus-changed.svg){class="forced-white-background" width="300px"} |

### cellWidth

`cellWidth`: Horizontal spacing unit used to position cells and size busbars. The positioning grid uses
half this width; increasing it spreads feeders horizontally. Default: `50`. Set with `setCellWidth(double)`.
The derived, read-only `busPadding` returned by `getBusPadding()` is `cellWidth / 4` (default: `12.5`);
it insets each end of a non-fictitious busbar.

| Default: `50` (`busPadding = 12.5`) | `90` (`busPadding = 22.5`) |
|:---:|:---:|
| ![Cell width of 50 units](../../_static/img/sld/layout/layoutParameters/cellWidth-default.svg){class="forced-white-background" width="300px"} | ![Cell width of 90 units](../../_static/img/sld/layout/layoutParameters/cellWidth-changed.svg){class="forced-white-background" width="300px"} |

### externCellHeight

`externCellHeight`: Fixed height allocated to external cells, excluding `stackHeight`, when
`adaptCellHeightToContent` is `false`. It is ignored for automatic cell-height calculation.
Default: `250`. Set with `setExternCellHeight(double)`.
**Both examples below disable `adaptCellHeightToContent`** so the height change is visible.

| Default height: `250` | `350` |
|:---:|:---:|
| ![Fixed external cell height of 250 units](../../_static/img/sld/layout/layoutParameters/externCellHeight-default.svg){class="forced-white-background" width="300px"} | ![Fixed external cell height of 350 units](../../_static/img/sld/layout/layoutParameters/externCellHeight-changed.svg){class="forced-white-background" width="300px"} |

### internCellHeight

`internCellHeight`: Vertical spacing unit for internal cells, which connect busbars rather than terminate
in a feeder. It controls the height and offset of non-flat internal couplings.
Default: `40`. Set with `setInternCellHeight(double)`.

| Default: `40` | `80` |
|:---:|:---:|
| ![Internal cell height of 40 units](../../_static/img/sld/layout/layoutParameters/internCellHeight-default.svg){class="forced-white-background" width="300px"} | ![Internal cell height of 80 units](../../_static/img/sld/layout/layoutParameters/internCellHeight-changed.svg){class="forced-white-background" width="300px"} |

### stackHeight

`stackHeight`: Height reserved next to the busbars for the legs of external cells, including stacked
connections from several busbars to one feeder. Increasing it moves the cell body farther from the busbars.
Default: `30`. Set with `setStackHeight(double)`.

| Default: `30` | `70` |
|:---:|:---:|
| ![Stack height of 30 units](../../_static/img/sld/layout/layoutParameters/stackHeight-default.svg){class="forced-white-background" width="300px"} | ![Stack height of 70 units](../../_static/img/sld/layout/layoutParameters/stackHeight-changed.svg){class="forced-white-background" width="300px"} |

### horizontalSnakeLinePadding

`horizontalSnakeLinePadding`: Horizontal spacing between parallel **vertical** sections of routed connections
("snake lines") **inside a substation**, for example between two voltage levels of a horizontal substation diagram.
It only has a visible effect when several connections need separate lanes.
Default: `20`. Set with `setHorizontalSnakeLinePadding(double)`.
In the example, `T1` and `T2` leave `A400` from the top and enter `A225` from the bottom, so they cross the gap
between the two voltage levels in two vertical lanes (where the transformer symbols are drawn).
Increasing the padding moves these lanes apart and widens the gap.
Lines `L1` and `L2`, between substations, are routed by the zone layout and do not use this padding.

| Default: `20` | `60` |
|:---:|:---:|
| ![Horizontal snake-line padding of 20 units](../../_static/img/sld/layout/layoutParameters/horizontalSnakeLinePadding-default.svg){class="forced-white-background" width="400px"} | ![Horizontal snake-line padding of 60 units](../../_static/img/sld/layout/layoutParameters/horizontalSnakeLinePadding-changed.svg){class="forced-white-background" width="400px"} |

### verticalSnakeLinePadding

`verticalSnakeLinePadding`: Vertical spacing between parallel **horizontal** sections of snake lines routed
above or below the voltage levels of a substation **inside a substation**. It only has a visible effect when several connections need separate lanes.
Default: `25`. Set with `setVerticalSnakeLinePadding(double)`.
In the example, `T1` and `T2` run in two horizontal lanes above `A400` and two below `A225`;
increasing the padding moves these lanes apart.
Lines `L1` and `L2`, between substations, are routed by the zone layout and do not use this padding.

| Default: `25` | `60` |
|:---:|:---:|
| ![Vertical snake-line padding of 25 units](../../_static/img/sld/layout/layoutParameters/verticalSnakeLinePadding-default.svg){class="forced-white-background" width="400px"} | ![Vertical snake-line padding of 60 units](../../_static/img/sld/layout/layoutParameters/verticalSnakeLinePadding-changed.svg){class="forced-white-background" width="400px"} |

### spaceForFeederInfos

`spaceForFeederInfos`: Space reserved along each feeder for power/current arrows and their labels.
The feeder span is `spaceForFeederInfos + maxComponentHeight` (default: `62`).
Increasing this setting lengthens feeders; it does not change which information is displayed.
Default: `50`. Set with `setSpaceForFeederInfos(double)`.

| Default: `50` | `100` |
|:---:|:---:|
| ![50 units reserved for feeder information](../../_static/img/sld/layout/layoutParameters/spaceForFeederInfos-default.svg){class="forced-white-background" width="300px"} | ![100 units reserved for feeder information](../../_static/img/sld/layout/layoutParameters/spaceForFeederInfos-changed.svg){class="forced-white-background" width="300px"} |

## Automatic cell height

### adaptCellHeightToContent

`adaptCellHeightToContent`: Chooses how external cell heights are calculated.
Default: `true`. Set with `setAdaptCellHeightToContent(boolean)`.

- `true`: Calculate the height needed by the cell contents, using `maxComponentHeight`,
  `minSpaceBetweenComponents` and `minExternCellHeight`. Cells on the same side of a voltage level
  share the maximum required height.
- `false`: Use `externCellHeight` instead of calculating the height from the contents.

| Default: `true` | `false` |
|:---:|:---:|
| ![Cell heights adapted to their contents](../../_static/img/sld/layout/layoutParameters/adaptCellHeightToContent-default.svg){class="forced-white-background" width="300px"} | ![Fixed cell heights](../../_static/img/sld/layout/layoutParameters/adaptCellHeightToContent-changed.svg){class="forced-white-background" width="300px"} |

### maxComponentHeight

`maxComponentHeight`: Assumed component height used for automatic cell-height calculation, together with
`minSpaceBetweenComponents`. It also contributes to the feeder span and feeder-label positioning,
even when automatic cell sizing is disabled. It does **not** resize the symbols supplied by the component library.
Default: `12`. Set with `setMaxComponentHeight(double)`.

| Default: `12` | `30` |
|:---:|:---:|
| ![Assumed component height of 12 units](../../_static/img/sld/layout/layoutParameters/maxComponentHeight-default.svg){class="forced-white-background" width="300px"} | ![Assumed component height of 30 units](../../_static/img/sld/layout/layoutParameters/maxComponentHeight-changed.svg){class="forced-white-background" width="300px"} |

### minSpaceBetweenComponents

`minSpaceBetweenComponents`: Spacing added to `maxComponentHeight` when estimating the height of cell
bodies. Increasing it separates components vertically when `adaptCellHeightToContent` is `true`.
The effect can be masked by `minExternCellHeight` for short feeders.
Default: `15`. Set with `setMinSpaceBetweenComponents(double)`.

| Default: `15` | `40` |
|:---:|:---:|
| ![Minimum component spacing of 15 units](../../_static/img/sld/layout/layoutParameters/minSpaceBetweenComponents-default.svg){class="forced-white-background" width="300px"} | ![Minimum component spacing of 40 units](../../_static/img/sld/layout/layoutParameters/minSpaceBetweenComponents-changed.svg){class="forced-white-background" width="300px"} |

### minExternCellHeight

`minExternCellHeight`: Lower bound for the calculated external cell body height when
`adaptCellHeightToContent` is `true`. The feeder span and `stackHeight` are added to this height;
it is not a lower bound for the total diagram height.
Default: `80`. Set with `setMinExternCellHeight(double)`.

| Default: `80` | `200` |
|:---:|:---:|
| ![Minimum external cell body height of 80 units](../../_static/img/sld/layout/layoutParameters/minExternCellHeight-default.svg){class="forced-white-background" width="300px"} | ![Minimum external cell body height of 200 units](../../_static/img/sld/layout/layoutParameters/minExternCellHeight-changed.svg){class="forced-white-background" width="300px"} |

## Padding and alignment

### voltageLevelPadding

`voltageLevelPadding`: Padding around each voltage level, also used to reserve room for connections
around and between voltage levels. Default: `(20, 60, 20, 60)` in **left, top, right, bottom** order.
Set with `setVoltageLevelPadding(left, top, right, bottom)`.
The example draws substation `A` of the snake-line network, with its two voltage levels: increasing the left and right
padding widens the gap between `A400` and `A225`, and increasing the top and bottom padding moves the snake lines
farther from the voltage levels. Note that this does not increase the padding between snakelines.

| Default: `(20, 60, 20, 60)` | `(60, 100, 60, 100)` |
|:---:|:---:|
| ![Default voltage-level padding](../../_static/img/sld/layout/layoutParameters/voltageLevelPadding-default.svg){class="forced-white-background" width="350px"} | ![Increased voltage-level padding](../../_static/img/sld/layout/layoutParameters/voltageLevelPadding-changed.svg){class="forced-white-background" width="350px"} |

### diagramPadding

`diagramPadding`: Outer padding around the complete diagram. Default: `(20, 20, 20, 20)` in
**left, top, right, bottom** order. Set with `setDiagrammPadding(left, top, right, bottom)`
(note the double `m` in the Java method name).

| Default: `(20, 20, 20, 20)` | `(60, 60, 60, 60)` |
|:---:|:---:|
| ![Default diagram padding](../../_static/img/sld/layout/layoutParameters/diagramPadding-default.svg){class="forced-white-background" width="300px"} | ![Increased diagram padding](../../_static/img/sld/layout/layoutParameters/diagramPadding-changed.svg){class="forced-white-background" width="300px"} |

### busbarsAlignment

`busbarsAlignment`: Vertical alignment of busbar rows across voltage levels in a **horizontal substation layout**.
Default: `FIRST`. Set with `setBusbarsAlignment(LayoutParameters.Alignment)`.

- `FIRST`: Align the first (topmost) busbar rows.
- `LAST`: Align the last (bottommost) busbar rows.
- `MIDDLE`: Align the midpoint between the first and last busbar rows.
- `NONE`: Do not align busbars; use the same top origin for the voltage-level diagrams instead.
  Their busbars can then be at different heights when their top feeders have different heights.

In the example, `S2` has three busbar rows and a taller top feeder, while `S1` has a single busbar and a shorter top feeder.
With `FIRST`, `LAST` and `MIDDLE`, the `S1` busbar is level with the first, third and second `S2` busbar respectively.
With `NONE`, the tops of `S1` and `S2` are level, so the `S1` busbar ends up above the first `S2` busbar.

| `FIRST` (default) | `LAST` | `MIDDLE` | `NONE` |
|:---:|:---:|:---:|:---:|
| ![First busbar rows aligned](../../_static/img/sld/layout/layoutParameters/busbarsAlignment-FIRST.svg){class="forced-white-background" width="200px"} | ![Last busbar rows aligned](../../_static/img/sld/layout/layoutParameters/busbarsAlignment-LAST.svg){class="forced-white-background" width="200px"} | ![Busbar row midpoints aligned](../../_static/img/sld/layout/layoutParameters/busbarsAlignment-MIDDLE.svg){class="forced-white-background" width="200px"} | ![Voltage-level tops aligned instead of busbars](../../_static/img/sld/layout/layoutParameters/busbarsAlignment-NONE.svg){class="forced-white-background" width="200px"} |

## Graph preparation and routing

### componentsOnBusbars

`componentsOnBusbars`: List of component-type names eligible to be placed directly on busbars.
Default: `["DISCONNECTOR"]`. Set with `setComponentsOnBusbars(List<String>)`, using names such as
`SldComponentTypeName.DISCONNECTOR` and `SldComponentTypeName.BREAKER`.
This is an extensible list, not an enum of layout modes. An empty list keeps components off the busbars;
adding `BREAKER` also allows directly connected breakers on the busbars. Only eligible connections are affected,
not every component of a listed type anywhere in the diagram.

| Value | Diagram |
|:---|:---:|
| `["DISCONNECTOR"]` (default) | ![Disconnectors on busbars](../../_static/img/sld/layout/layoutParameters/componentsOnBusbars-none-default.svg){class="forced-white-background" width="300px"} |
| `[]` | ![No components on busbars](../../_static/img/sld/layout/layoutParameters/componentsOnBusbars-none-changed.svg){class="forced-white-background" width="300px"} |
| `["DISCONNECTOR", "BREAKER"]` | ![Disconnectors and directly connected breakers on busbars](../../_static/img/sld/layout/layoutParameters/componentsOnBusbars-switches-changed.svg){class="forced-white-background" width="300px"} |

### removeFictitiousSwitchNodes

`removeFictitiousSwitchNodes`: Whether fictitious switches are removed from the diagram graph during
layout preparation. It does not remove switches from the IIDM network.
Default: `false`. Set with `setRemoveFictitiousSwitchNodes(boolean)`.

- `false`: Keep fictitious switch symbols (the maroon breaker in the example).
- `true`: Remove fictitious switch nodes and reconnect their neighbors.

| Default: `false` | `true` |
|:---:|:---:|
| ![Fictitious breaker retained](../../_static/img/sld/layout/layoutParameters/removeFictitiousSwitchNodes-default.svg){class="forced-white-background" width="300px"} | ![Fictitious breaker removed](../../_static/img/sld/layout/layoutParameters/removeFictitiousSwitchNodes-changed.svg){class="forced-white-background" width="300px"} |

### zoneLayoutSnakeLinePadding

`zoneLayoutSnakeLinePadding`: Integer routing margin used by zone layouts (diagrams of several substations),
including the space between substations in a matrix layout and the routing area around positioned substations.
Unlike `horizontalSnakeLinePadding` and `verticalSnakeLinePadding`, it does not space the snake lines inside a substation. This is only useful for snakelines **between substations**.
Default: `90`. Set with `setZoneLayoutSnakeLinePadding(int)`.
The examples draw the snake-line network (substations `A` and `B`) in a one-row `MatrixZoneLayoutFactory` layout:
increasing the margin widens the gap crossed by lines `L1` and `L2` between `A225` and `B225`, and the margin around the substations,
while the transformer lanes inside substation `A` keep the same spacing.

| Default: `90` | `180` |
|:---:|:---:|
| ![Zone routing margin of 90 units](../../_static/img/sld/layout/layoutParameters/zoneLayoutSnakeLinePadding-default.svg){class="forced-white-background" width="400px"} | ![Zone routing margin of 180 units](../../_static/img/sld/layout/layoutParameters/zoneLayoutSnakeLinePadding-changed.svg){class="forced-white-background" width="400px"} |

### displayTeePointsInVoltageLevels

`displayTeePointsInVoltageLevels`: Whether the graph builder represents a supported line tee point as
a shared junction inside the voltage level. Default: `false`.
Set with `setDisplayTeePointsInVoltageLevels(boolean)` **before building the graph**;
`SingleLineDiagram.drawVoltageLevel` passes this setting to the graph builder.
The recognized pattern is a remote fictitious voltage level with three lines.

- `false`: Represent the lines as separate feeders.
- `true`: Show the common tee-point junction and its line branches.

| Default: `false` | `true` |
|:---:|:---:|
| ![Separate line feeders without a tee point](../../_static/img/sld/layout/layoutParameters/displayTeePointsInVoltageLevels-default.svg){class="forced-white-background" width="440px"} | ![Shared tee-point junction](../../_static/img/sld/layout/layoutParameters/displayTeePointsInVoltageLevels-changed.svg){class="forced-white-background" width="440px"} |

### threeWindingsTransformerFeederInfoMode

`threeWindingsTransformerFeederInfoMode`: Defines on which leg of the three-winding transformer power and current arrows are displayed.
Possible values are:
- `ONLY_OUTSIDE_VOLTAGE_LEVEL` (default): display on the two outer legs of the three-winding transformer.
- `ONLY_INSIDE_VOLTAGE_LEVEL`: display on the inner leg of the three-winding transformer.
- `FULL_3WT`: display on all three legs of the three-winding transformer.

To set, use the `setThreeWindingsTransformerFeederInfoMode` method.

|                                                                    Default (ONLY_OUTSIDE_VOLTAGE_LEVEL)                                                                     |                                                                         ONLY_INSIDE_VOLTAGE_LEVEL                                                                         |                                                                               FULL_3WT                                                                               |
|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:-------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|:--------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| <div style="width:240px">![3wt arrows outside](../../_static/img/sld/layout/layoutParameters/threeWinding_arrow_display_outside.svg){class="forced-white-background"}</div> | <div style="width:190px">![3wt arrows inside](../../_static/img/sld/layout/layoutParameters/threeWinding_arrow_display_inside.svg){class="forced-white-background"}</div> | <div style="width:190px">![3wt arrows all](../../_static/img/sld/layout/layoutParameters/threeWinding_arrow_display_full.svg){class="forced-white-background"}</div> |

Note that adding arrows to the internal leg of the three-winding transformer will increase the height of all vertical feeders of that voltage level by the span of the arrows.

## Unused parameters

### horizontalBusPadding

`horizontalBusPadding`: Stored horizontal bus-padding setting. Default: `20`. Set with
`setHorizontalBusPadding(double)`. **The current layout implementations do not read this parameter**,
so changing it does not change the diagram. The actual bus-end inset is derived from `cellWidth`
(see below); this parameter does not control that inset.

| Default: `20` | `60` (no effect) |
|:---:|:---:|
| ![Default stored horizontal bus padding](../../_static/img/sld/layout/layoutParameters/horizontalBusPadding-default.svg){class="forced-white-background" width="300px"} | ![Unchanged diagram with horizontal bus padding set to 60](../../_static/img/sld/layout/layoutParameters/horizontalBusPadding-changed.svg){class="forced-white-background" width="300px"} |


### componentsSize

`componentsSize`: Optional map from component-type names to `ComponentSize(width, height)`.
Default: `null`. Set with `setComponentsSize(Map<String, ComponentSize>)`.
It is excluded from layout-parameter JSON serialization. **The current layouts and SVG writer do not read this
map**, so it does not resize symbols or change spacing. Symbol dimensions come from the component library;
use `maxComponentHeight` to change the height assumption used by automatic cell sizing.

| Default: `null` | `{"BREAKER": ComponentSize(40, 40)}` (no effect) |
|:---:|:---:|
| ![Default component-size map](../../_static/img/sld/layout/layoutParameters/componentsSize-default.svg){class="forced-white-background" width="300px"} | ![Unchanged diagram with a breaker-size entry](../../_static/img/sld/layout/layoutParameters/componentsSize-changed.svg){class="forced-white-background" width="300px"} |
