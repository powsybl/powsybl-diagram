# Customizing single-line-diagrams

The `SldParameters` class allows users to customize their single-line diagrams.

## Customization options

- Customize the svg rendering: see the `SvgParameters` class.
- Customize the layout: see the `LayoutParameters` class.
- Choose the component library: see the `ComponentLibrary` class.
- Customize labels and decorators: see the `LabelProviderFactory` and `LabelProvider` interfaces.
- Highlight information on the diagram: see the `LabelProviderFactory` and `LabelProvider` interfaces.
- Choose the layout algorithm for voltage levels: see the `VoltageLevelLayoutFactoryCreator` interface.
- Choose the layout algorithm for substations: see the `SubstationLayoutFactory` interface.
- Choose the layout algorithm for multi-substation diagrams: see the `ZoneLayoutFactory` interface.
- Customize SVG identifier generation: see `IdProviderFactory` and `IdProvider`.


## How to use it

Default values are defined for each customization aspect.

Users only need to define what they want to customize. In the following example, a customized `ComponentLibrary` is set, 
as well as a customized `StyleProvider`.

```java
SldParameters sldParameters = new SldParameters()
        .setComponentLibrary(componentLibrary)
        .setStyleProviderFactory(styleProviderFactory);
```

The `sldParameters` object should be then passed as an attribute to one of the `SingleLineDiagram` `draw` function. For example:

```java
SingleLineDiagram.draw(network, voltageLevelOrSubstationId, pathToSvgFile, sldParameters);
```

## SVG identifier provider

An `IdProvider` generates identifiers for SVG elements so that they can be
distinguished and referenced.
By default, `SldParameters` uses `LegacyIdProvider`, which preserves the historical
identifier format. For compatibility with existing configurations, `prefixId`
remains in `SvgParameters`: it is passed to the identifier provider factory and
is also used by the default legend writer. Use a different prefix for each
diagram displayed on the same page to reduce identifier collisions between diagrams.

To use another strategy, configure an `IdProviderFactory`:

```java
SldParameters sldParameters = new SldParameters()
        .setSvgParameters(new SvgParameters().setPrefixId("diagram-"))
        .setIdProviderFactory(IntIdProvider::new);
```

The standard drawing methods call the factory for each diagram. `IntIdProvider`
assigns successive numbers to identifiers, while `LegacyIdProvider` retains the
historical format, which does not guarantee uniqueness for all inputs. Custom
providers should generate distinct identifiers for distinct SVG elements; callers
must not assume that repeated calls with the same arguments return the same identifier.
