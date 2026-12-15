/**
 * Copyright (c) 2021-2025, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.nad.svg;

import com.powsybl.commons.PowsyblException;
import com.powsybl.commons.exceptions.UncheckedXmlStreamException;
import com.powsybl.commons.xml.XmlUtil;
import com.powsybl.diagram.components.ComponentSize;
import com.powsybl.diagram.util.CssUtil;
import com.powsybl.nad.library.NadComponentLibrary;
import com.powsybl.nad.model.*;
import com.powsybl.nad.routing.EdgeRouting;
import com.powsybl.nad.utils.RadiusUtils;
import org.apache.commons.io.output.WriterOutputStream;
import org.apache.commons.lang3.StringUtils;
import org.jgrapht.alg.util.Pair;
import org.w3c.dom.Element;

import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.transform.Result;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXResult;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author Florian Dupuy {@literal <florian.dupuy at rte-france.com>}
 */
public class SvgWriter {

    private static final String INDENT = "    ";
    private static final String SVG_NAMESPACE_URI = "http://www.w3.org/2000/svg";
    private static final String XHTML_NAMESPACE_URI = "http://www.w3.org/1999/xhtml";
    private static final String SVG_ROOT_ELEMENT_NAME = "svg";
    private static final String STYLE_ELEMENT_NAME = "style";
    private static final String GROUP_ELEMENT_NAME = "g";
    private static final String POLYLINE_ELEMENT_NAME = "polyline";
    private static final String PATH_ELEMENT_NAME = "path";
    private static final String CIRCLE_ELEMENT_NAME = "circle";
    private static final String RECT_ELEMENT_NAME = "rect";
    private static final String TEXT_ELEMENT_NAME = "text";
    private static final String FOREIGN_OBJECT_ELEMENT_NAME = "foreignObject";
    private static final String DIV_ELEMENT_NAME = "div";
    private static final String SPAN_ELEMENT_NAME = "span";
    private static final String USE_ELEMENT_NAME = "use";
    private static final String ID_ATTRIBUTE = "id";
    private static final String WIDTH_ATTRIBUTE = "width";
    private static final String HEIGHT_ATTRIBUTE = "height";
    private static final String VIEW_BOX_ATTRIBUTE = "viewBox";
    private static final String DESCRIPTION_ATTRIBUTE = "desc";
    private static final String CLASS_ATTRIBUTE = "class";
    private static final String STYLE_ATTRIBUTE = "style";
    private static final String TRANSFORM_ATTRIBUTE = "transform";
    private static final String CIRCLE_RADIUS_ATTRIBUTE = "r";
    private static final String PATH_D_ATTRIBUTE = "d";
    private static final String X_ATTRIBUTE = "x";
    private static final String Y_ATTRIBUTE = "y";
    private static final String POINTS_ATTRIBUTE = "points";
    private static final String HREF_ATTRIBUTE = "href";
    private static final String TEXT_ANCHOR_MIDDLE = "text-anchor:middle";

    private final SvgParameters svgParameters;
    private final EdgeRouting edgeRouting;
    private final NadComponentLibrary componentLibrary;

    public SvgWriter(SvgParameters svgParameters, NadComponentLibrary componentLibrary,
                     EdgeRouting edgeRouting) {
        this.svgParameters = Objects.requireNonNull(svgParameters);
        this.componentLibrary = Objects.requireNonNull(componentLibrary);
        this.edgeRouting = Objects.requireNonNull(edgeRouting);
    }

    public void writeSvg(Graph graph, Path svgFile) {
        Objects.requireNonNull(svgFile);
        Path dir = svgFile.toAbsolutePath().getParent();
        String svgFileName = svgFile.getFileName().toString();
        if (!svgFileName.endsWith(".svg")) {
            svgFileName = svgFileName + ".svg";
        }
        try (OutputStream svgOs = new BufferedOutputStream(Files.newOutputStream(dir.resolve(svgFileName)))) {
            writeSvg(graph, svgOs);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void writeSvg(Graph graph, Writer svgWriter) {
        try (WriterOutputStream svgOs = WriterOutputStream.builder()
            .setWriter(svgWriter)
            .setCharset(StandardCharsets.UTF_8)
            .get()) {
            writeSvg(graph, svgOs);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeSvg(Graph graph, OutputStream svgOs) {
        Objects.requireNonNull(graph);
        Objects.requireNonNull(svgOs);

        // Style expected to be already applied to the graph
        if (!graph.isStyleApplied()) {
            throw new PowsyblException("Style must be applied to the graph");
        }

        // Edge coordinates need to be computed first, based on svg parameters
        edgeRouting.run(graph, svgParameters);

        try {
            XMLStreamWriter writer = XmlUtil.initializeWriter(true, INDENT, svgOs);
            addSvgRoot(graph, writer);
            addStyle(graph, writer);
            if (this.svgParameters.isHighlightGraph()) {
                drawHighlightedSection(graph, writer);
            }
            drawVoltageLevelNodes(graph, writer);
            drawInjections(graph, writer);
            drawBranchEdges(graph, writer);
            drawThreeWtEdges(graph, writer);
            drawThreeWtNodes(graph, writer);
            drawAcDcConverterEdges(graph, writer);
            drawAcDcConverterNodes(graph, writer);
            if (svgParameters.isEdgeInfosIncluded()) {
                drawEdgeInfos(graph, writer);
            }
            if (svgParameters.isVoltageLevelLegendsIncluded()) {
                drawTextEdges(graph, writer);
                drawTextNodes(graph, writer);
            }

            writer.writeEndDocument();
        } catch (XMLStreamException e) {
            throw new UncheckedXmlStreamException(e);
        }
    }

    private void drawHighlightedSection(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.HIGHLIGHT_CLASS);
        drawHighlightVoltageLevelNodes(graph, writer);
        drawHighlightBranchEdges(graph, writer);
        drawHighlightThreeWtEdges(graph, writer);
        writer.writeEndElement();
    }

    private void drawInjections(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        if (!graph.getInjections().isEmpty()) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.INJECTIONS_CLASS);
            for (VoltageLevelNode vlNode : graph.getVoltageLevelNodesStream().filter(VoltageLevelNode::isVisible).toList()) {
                drawInjections(vlNode, writer);
            }
            writer.writeEndElement();
        }
    }

    private void drawInjections(VoltageLevelNode vlNode, XMLStreamWriter writer) throws XMLStreamException {
        if (vlNode.getBusNodes().stream().mapToInt(BusNode::getInjectionCount).anyMatch(nb -> nb > 0)) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writeStyleClasses(writer, vlNode.getStyleClasses());
            for (BusNode busNode : vlNode.getBusNodes()) {
                drawInjections(busNode, writer);
            }
            writer.writeEndElement();
        }
    }

    private void drawInjections(BusNode busNode, XMLStreamWriter writer) throws XMLStreamException {
        if (busNode.getInjectionCount() == 0) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writeStyleClasses(writer, busNode.getStyleClasses());
        for (Injection injection : busNode.getInjections()) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writeId(writer, injection);
            writeStyleClasses(writer, injection.getStyleClasses());
            writeStyleAttribute(writer, injection.getStyle());
            insertName(writer, injection::getName);
            drawInjectionEdge(injection, writer);
            drawInjectionIcon(injection, writer);
            writer.writeEndElement();
        }
        writer.writeEndElement();

    }

    private void drawInjectionEdge(Injection injection, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeStyleClasses(writer, StyleProvider.EDGE_PATH_CLASS);
        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(injection.getEdge()));
    }

    private void drawInjectionIcon(Injection injection, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);

        writer.writeEmptyElement(CIRCLE_ELEMENT_NAME);
        double radius = svgParameters.getInjectionCircleRadius();
        Point circleCenter = injection.getInjectionPoint().atDistance(-radius, injection.getBusNodePoint());
        writer.writeAttribute("cx", getFormattedValue(circleCenter.x()));
        writer.writeAttribute("cy", getFormattedValue(circleCenter.y()));
        writer.writeAttribute(CIRCLE_RADIUS_ATTRIBUTE, getFormattedValue(radius));

        insertSvgComponent(injection, writer);

        writer.writeEndElement();
    }

    private void insertSvgComponent(Injection injection, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(injection.getIconOrigin(svgParameters.getInjectionCircleRadius())));

        String componentType = injection.getComponentType();
        writeSvgComponent(writer, componentType, "Cannot insert SVG for injection of type " + injection.getType());
    }

    private void drawComponentOnBranchEdgeMiddle(XMLStreamWriter writer, String componentType) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        ComponentSize componentSize = componentLibrary.getComponentsSize().getOrDefault(componentType, null);

        if (componentSize == null) {
            throw new PowsyblException("Cannot find size for component of type " + componentType);
        }
        Point trans = new Point(-componentSize.width() / 2, -componentSize.height() / 2);
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(trans));

        writeSvgComponent(writer, componentType, "Cannot insert SVG component of type " + componentType + " on branch edge middle");
    }

    private void writeSvgComponent(XMLStreamWriter writer, String componentType, String errorMessage) throws XMLStreamException {
        Result result = new SAXResult(new SvgContentHandlerToXMLStreamWriter(writer));
        writeStyleClasses(writer, componentLibrary.getComponentStyleClass(componentType).map(List::of).orElse(List.of()));

        try {
            Transformer transformer = componentLibrary.getSvgTransformer();
            Map<String, List<Element>> subComponents = componentLibrary.getSvgElements(componentType);
            if (subComponents != null) {
                for (Map.Entry<String, List<Element>> scEntry : subComponents.entrySet()) {
                    List<String> edgeStyleClasses = componentLibrary.getSubComponentStyleClass(componentType, scEntry.getKey())
                        .map(List::of).orElse(List.of());
                    writeStyleClasses(writer, edgeStyleClasses);
                    for (Element element : scEntry.getValue()) {
                        transformer.transform(new DOMSource(element), result);
                    }
                }
            }
        } catch (TransformerException e) {
            throw new PowsyblException(errorMessage, e);
        }
        writer.writeEndElement();
    }

    private void drawBranchEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.BRANCH_EDGES_CLASS);
        for (BranchEdge edge : graph.getBranchEdges()) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writeId(writer, edge);
            writeStyleClasses(writer, edge.getStyleClasses());
            insertName(writer, edge::getName);
            drawHalfEdge(graph, writer, edge, BranchEdge.Side.ONE);
            drawHalfEdge(graph, writer, edge, BranchEdge.Side.TWO);
            drawEdgeCenter(writer, edge);
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }

    private void drawHighlightBranchEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.BRANCH_EDGES_CLASS);
        for (BranchEdge edge : graph.getBranchEdges()) {
            drawHighlightHalfEdge(graph, writer, edge, BranchEdge.Side.ONE);
            drawHighlightHalfEdge(graph, writer, edge, BranchEdge.Side.TWO);
        }
        writer.writeEndElement();
    }

    private void drawEdgeMiddleLabel(String edgeLabel, double edgeEndAngle, XMLStreamWriter writer, List<String> classes) throws XMLStreamException {
        drawLabel(writer, edgeLabel, 0, TEXT_ANCHOR_MIDDLE, computeTextAngle(edgeEndAngle), X_ATTRIBUTE, classes);
    }

    private void drawHalfEdgeLabel(String edgeLabel, BranchEdge edge, BranchEdge.Side side, XMLStreamWriter writer,
                                   List<String> classes) throws XMLStreamException {
        double edgeEndAngle = edge.getEdgeEndAngle(side);
        drawLabel(writer, edgeLabel, 0, TEXT_ANCHOR_MIDDLE, computeTextAngle(edgeEndAngle), X_ATTRIBUTE, classes);
    }

    private double computeTextAngle(double edgeEndAngle) {
        return Math.cos(edgeEndAngle) < 0 ? edgeEndAngle - Math.PI : edgeEndAngle;
    }

    private void drawEdgeCenter(XMLStreamWriter writer, BranchEdge edge) throws XMLStreamException {
        if (!edge.isVisible(BranchEdge.Side.ONE) && !edge.isVisible(BranchEdge.Side.TWO)) {
            return;
        }
        if (BranchEdge.BOUNDARY_LINE_EDGE.equals(edge.getType())) {
            return;
        }
        if (!BranchEdge.LINE_EDGE.equals(edge.getType())) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            switch (edge.getType()) {
                case BranchEdge.PST_EDGE, BranchEdge.TWO_WT_EDGE:
                    draw2Wt(writer, edge);
                    break;
                case BranchEdge.HVDC_LINE_LCC_EDGE, BranchEdge.HVDC_LINE_VSC_EDGE:
                    drawConverterStation(writer, edge);
                    break;
                default:
                    break;
            }
            writer.writeEndElement();
        }
    }

    private void draw2Wt(XMLStreamWriter writer, BranchEdge edge) throws XMLStreamException {
        draw2WtWinding(writer, edge, BranchEdge.Side.ONE);
        draw2WtWinding(writer, edge, BranchEdge.Side.TWO);
        if (BranchEdge.PST_EDGE.equals(edge.getType())) {
            drawPstArrow(writer, edge);
        }
    }

    private void drawConverterStation(XMLStreamWriter writer, BranchEdge edge) throws XMLStreamException {
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        List<Point> line1 = edge.getPoints(BranchEdge.Side.ONE);
        List<Point> line2 = edge.getPoints(BranchEdge.Side.TWO);
        List<Point> points = new ArrayList<>(2);
        double halfWidth = svgParameters.getConverterStationWidth() / 2;
        if (line1.size() > 2) {
            points.add(line1.get(2).atDistance(halfWidth, line1.get(1)));
            points.add(line2.get(2).atDistance(halfWidth, line2.get(1)));
        } else {
            points.add(line1.get(1).atDistance(halfWidth, line1.get(0)));
            points.add(line2.get(1).atDistance(halfWidth, line2.get(0)));
        }
        String lineFormatted = points.stream()
                .map(point -> getFormattedValue(point.x()) + "," + getFormattedValue(point.y()))
                .collect(Collectors.joining(" "));
        writer.writeAttribute(POINTS_ATTRIBUTE, lineFormatted);
        // Carry the voltage-level style classes of both sides
        writeStyleClasses(writer, bothSidesStyleClasses(edge), StyleProvider.HVDC_CLASS);
    }

    private static List<String> bothSidesStyleClasses(BranchEdge edge) {
        return Stream.concat(
                edge.getEdgeStyleInfo(BranchEdge.Side.ONE).styleClasses().stream(),
                edge.getEdgeStyleInfo(BranchEdge.Side.TWO).styleClasses().stream())
            .distinct()
            .toList();
    }

    private void drawThreeWtEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        List<ThreeWtEdge> threeWtEdges = graph.getThreeWtEdges();
        if (threeWtEdges.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.THREE_WT_EDGES_CLASS);
        for (ThreeWtEdge edge : threeWtEdges) {
            drawThreeWtEdge(writer, edge);
        }
        writer.writeEndElement();
    }

    private void drawHighlightThreeWtEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        List<ThreeWtEdge> threeWtEdges = graph.getThreeWtEdges();
        if (threeWtEdges.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.THREE_WT_EDGES_CLASS);
        for (ThreeWtEdge edge : threeWtEdges) {
            drawHighlightThreeWtEdge(writer, edge);
        }
        writer.writeEndElement();
    }

    /**
     * Draw all AcDcConverterEdges.
     *
     * @param graph  The graph representation of the network.
     * @param writer The XML writer.
     */
    private void drawAcDcConverterEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        List<AcDcConverterEdge> converterEdges = graph.getAcDcConverterEdges();
        if (converterEdges.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.AC_DC_CONVERTER_EDGES_CLASS);
        for (AcDcConverterEdge edge : converterEdges) {
            drawAcDcConverterEdge(writer, edge);
        }
        writer.writeEndElement();
    }

    /**
     * Draw an AcDcConverterEdge.
     *
     * @param writer The XML writer.
     * @param edge   the AcDcConverterEdge.
     */
    private void drawAcDcConverterEdge(XMLStreamWriter writer, AcDcConverterEdge edge) throws XMLStreamException {
        if (!edge.isVisible()) {
            return;
        }
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writeId(writer, edge);
        writeStyleClasses(writer, edge.getEdgeStyleInfo().styleClasses());
        insertName(writer, edge::getName);
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeStyleClasses(writer, StyleProvider.EDGE_PATH_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo().style());
        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(edge));
        writer.writeEndElement();
    }


    private void drawHalfEdge(Graph graph, XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        if (!edge.isVisible(side)) {
            return;
        }
        if (graph.isNotALoop(edge)) {
            drawHalfEdge(writer, edge, side);
        } else {
            drawLoopEdge(writer, edge, side);
        }
    }

    private void drawHalfEdge(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);

        writeStyleClasses(writer, edge.getEdgeStyleInfo(side).styleClasses(), StyleProvider.EDGE_PATH_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo(side).style());

        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(edge, side));
    }

    private void drawHighlightHalfEdge(Graph graph, XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        if (edge.isVisible(side) && graph.isNotALoop(edge)) {
            drawHighlightHalfEdge(writer, edge, side);
        }
    }

    private void drawHighlightHalfEdge(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeStyleClasses(writer, edge.getEdgeStyleInfo(side).highlightStyleClasses());
        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(edge, side));
    }

    private void drawLoopEdge(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        writer.writeEmptyElement(PATH_ELEMENT_NAME);
        writeStyleClasses(writer, edge.getEdgeStyleInfo(side).styleClasses(), StyleProvider.EDGE_PATH_CLASS);
        writer.writeAttribute(PATH_D_ATTRIBUTE, getLoopPathString(edge, side));
        writeStyleAttribute(writer, edge.getEdgeStyleInfo(side).style());
    }

    private String getPolylinePointsString(BranchEdge edge, BranchEdge.Side side) {
        return getPolylinePointsString(edge.getPoints(side));
    }

    private String getPolylinePointsString(ThreeWtEdge edge) {
        return getPolylinePointsString(edge.getPoints());
    }

    /**
     * @param edge An AcDcConverterEdge
     * @return The points of the edge.
     */
    private String getPolylinePointsString(AcDcConverterEdge edge) {
        return getPolylinePointsString(edge.getPoints());
    }

    private String getPolylinePointsString(List<Point> points) {
        return points.stream()
                .map(point -> getFormattedValue(point.x()) + "," + getFormattedValue(point.y()))
                .collect(Collectors.joining(" "));
    }

    private String getLoopPathString(BranchEdge edge, BranchEdge.Side side) {
        Object[] points = edge.getPoints(side).stream().flatMap(p -> Stream.of(p.x(), p.y())).toArray();
        return String.format(Locale.US, "M%.2f,%.2f L%.2f,%.2f C%.2f,%.2f %.2f,%.2f %.2f,%.2f", points);
    }

    private void drawThreeWtEdge(XMLStreamWriter writer, ThreeWtEdge edge) throws XMLStreamException {
        if (!edge.isVisible()) {
            return;
        }
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writeId(writer, edge);
        writeStyleClasses(writer, edge.getEdgeStyleInfo().styleClasses());
        insertName(writer, edge::getName);
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeStyleClasses(writer, StyleProvider.EDGE_PATH_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo().style());
        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(edge));
        writer.writeEndElement();
    }

    private void drawHighlightThreeWtEdge(XMLStreamWriter writer, ThreeWtEdge edge) throws XMLStreamException {
        if (!edge.isVisible()) {
            return;
        }
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writeStyleClasses(writer, edge.getEdgeStyleInfo().styleClasses());
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeStyleClasses(writer, edge.getEdgeStyleInfo().highlightStyleClasses());
        writer.writeAttribute(POINTS_ATTRIBUTE, getPolylinePointsString(edge));
        writer.writeEndElement();
    }

    private void drawThreeWtNodes(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        List<ThreeWtNode> threeWtNodes = graph.getThreeWtNodesStream().toList();
        if (threeWtNodes.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.THREE_WT_NODES_CLASS);
        for (ThreeWtNode threeWtNode : threeWtNodes) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writeId(writer, threeWtNode);
            writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(threeWtNode.getPosition()));
            writeStyleClasses(writer, threeWtNode.getStyleClasses());
            List<ThreeWtEdge> edges = graph.getThreeWtEdgeStream(threeWtNode).toList();
            for (ThreeWtEdge edge : edges) {
                draw3WtWinding(edge, threeWtNode, writer);
                if (ThreeWtEdge.PST_EDGE.equals(edge.getType())) {
                    drawPstArrow(writer, threeWtNode, edge);
                }
            }
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }

    private void draw3WtWinding(ThreeWtEdge edge, ThreeWtNode threeWtNode, XMLStreamWriter writer) throws XMLStreamException {
        double radius = svgParameters.getTransformerCircleRadius();
        Point circleCenter = edge.getPoints().get(1).atDistance(radius, threeWtNode.getPosition());
        writer.writeEmptyElement(CIRCLE_ELEMENT_NAME);
        writeStyleClasses(writer, edge.getEdgeStyleInfo().styleClasses(), StyleProvider.WINDING_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo().style());
        writer.writeAttribute("cx", getFormattedValue(circleCenter.x() - threeWtNode.getX()));
        writer.writeAttribute("cy", getFormattedValue(circleCenter.y() - threeWtNode.getY()));
        writer.writeAttribute(CIRCLE_RADIUS_ATTRIBUTE, getFormattedValue(svgParameters.getTransformerCircleRadius()));
    }

    private void drawPstArrow(XMLStreamWriter writer, ThreeWtNode threeWtNode, ThreeWtEdge edge) throws XMLStreamException {
        double arrowSize = 3 * svgParameters.getTransformerCircleRadius();

        double delta = switch (edge.getSide()) {
            case ONE -> 1.5 * Math.PI;
            case TWO -> 0.75 * Math.PI;
            case THREE -> Math.PI;
        };

        double rotationAngle = edge.getEdgeAngle() + delta;

        double radius = svgParameters.getTransformerCircleRadius();
        Point circleCenter = edge.getPoints().get(1).atDistance(radius, threeWtNode.getPosition());
        Point p = new Point(circleCenter.x() - threeWtNode.getX(), circleCenter.y() - threeWtNode.getY());
        double[] matrix = getTransformMatrix(arrowSize, arrowSize, rotationAngle, p);

        writer.writeEmptyElement(PATH_ELEMENT_NAME);
        writer.writeAttribute(PATH_D_ATTRIBUTE, getPstArrowPath(arrowSize));
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getMatrixString(matrix));
        writeStyleClasses(writer, edge.getEdgeStyleInfo().styleClasses(), StyleProvider.WINDING_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo().style());
    }

    /**
     * Draw all AcDcConverterNodes.
     *
     * @param graph  The graph representation of the network.
     * @param writer The XML writer.
     */
    private void drawAcDcConverterNodes(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        List<AcDcConverterNode> acDcConverterNodes = graph.getAcDcConverterNodesStream().toList();
        if (acDcConverterNodes.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.AC_DC_CONVERTER_NODES_CLASS);
        for (AcDcConverterNode converterNode : acDcConverterNodes) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writeId(writer, converterNode);
            writer.writeAttribute(TRANSFORM_ATTRIBUTE, getAcDcConverterTransformString(converterNode));
            writeStyleClasses(writer, converterNode.getStyleClasses());
            drawAcDcConverterBox(writer);
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }

    /**
     * @param converterNode An AcDcConverterNode.
     * @return The transform operation to apply to the converter node SVG representation.
     */
    private String getAcDcConverterTransformString(AcDcConverterNode converterNode) {
        String transform = getTranslateString(converterNode.getPosition()) + " " + getRotateString(converterNode.getAngle());
        if (converterNode.isMirrored()) {
            // Mirroring the box when it points leftwards keeps the AC symbol above the diagonal
            transform += " scale(1,-1)";
        }
        return transform;
    }

    /**
     * Draws the converter box in its local frame: a square centered on the origin, filled with the library component
     * corresponding to the converter type (AC side towards negative x and DC side towards positive x).
     *
     * @param writer The XML writer.
     */
    private void drawAcDcConverterBox(XMLStreamWriter writer) throws XMLStreamException {
        double h = AcDcConverterNode.BOX_SIZE / 2;

        writer.writeEmptyElement(RECT_ELEMENT_NAME);
        writer.writeAttribute(X_ATTRIBUTE, getFormattedValue(-h));
        writer.writeAttribute(Y_ATTRIBUTE, getFormattedValue(-h));
        writer.writeAttribute(WIDTH_ATTRIBUTE, getFormattedValue(2 * h));
        writer.writeAttribute(HEIGHT_ATTRIBUTE, getFormattedValue(2 * h));

        drawComponentOnBranchEdgeMiddle(writer, "AC_DC_CONVERTER");
    }

    private void drawEdgeInfos(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.EDGE_INFOS_CLASS);

        for (BranchEdge edge : graph.getBranchEdges()) {
            if (graph.isNotALoop(edge)) {
                drawBranchEdgeInfo(writer, edge, BranchEdge.Side.ONE);
                drawBranchEdgeInfo(writer, edge, BranchEdge.Side.TWO);
            } else {
                drawLoopEdgeInfo(writer, edge, BranchEdge.Side.ONE);
                drawLoopEdgeInfo(writer, edge, BranchEdge.Side.TWO);
            }
            drawBranchMiddleInfo(writer, edge);
        }

        for (ThreeWtEdge edge : graph.getThreeWtEdges()) {
            drawThreeWtEdgeInfo(writer, edge);
        }

        for (Injection injection : graph.getInjections()) {
            drawInjectionEdgeInfo(writer, injection);
        }

        writer.writeEndElement();
    }

    private void drawLoopEdgeInfo(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        if (edge.isVisible(side)) {
            Optional<SvgEdgeInfo> svgEdgeInfo = edge.getSvgEdgeInfo(side);
            if (svgEdgeInfo.isPresent()) {
                drawEdgeInfoOrLabel(writer, svgEdgeInfo.get(), edge.getPoints(side).get(1),
                    edge.getEdgeStartAngle(side), edge, this::drawEdgeInfoAsLabel);
            }
        }
    }

    private void drawBranchEdgeInfo(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        if (edge.isVisible(side)) {
            Optional<SvgEdgeInfo> svgEdgeInfo = edge.getSvgEdgeInfo(side);
            if (svgEdgeInfo.isPresent()) {
                drawEdgeInfoOrLabel(writer, svgEdgeInfo.get(), edge.getArrow(side),
                    edge.getArrowAngle(side), edge, this::drawEdgeInfoAsLabel);
            }
        }
    }

    private void drawBranchMiddleInfo(XMLStreamWriter writer, BranchEdge edge) throws XMLStreamException {
        if (!edge.isVisible(BranchEdge.Side.ONE) && !edge.isVisible(BranchEdge.Side.TWO)) {
            return;
        }
        Optional<SvgEdgeInfo> svgEdgeInfo = edge.getSvgEdgeInfoMiddle();
        if (svgEdgeInfo.isEmpty() || svgEdgeInfo.get().edgeInfo() == null || checkIfEdgeInfoIsEmpty(svgEdgeInfo.get().edgeInfo())) {
            return;
        }
        drawEdgeInfoOrLabel(writer, svgEdgeInfo.get(), edge.getMiddlePoint(),
            edge.getEdgeEndAngle(BranchEdge.Side.ONE), edge, this::drawEdgeInfoAsLabel);
    }

    private void drawThreeWtEdgeInfo(XMLStreamWriter writer, ThreeWtEdge edge) throws XMLStreamException {
        if (edge.isVisible()) {
            Optional<SvgEdgeInfo> svgEdgeInfo = edge.getSvgEdgeInfo();
            if (svgEdgeInfo.isPresent()) {
                drawEdgeInfoOrLabel(writer, svgEdgeInfo.get(), edge.getArrowPoint(),
                    edge.getEdgeAngle(), edge, this::drawEdgeInfoAsLabel);
            }
        }
    }

    private void drawInjectionEdgeInfo(XMLStreamWriter writer, Injection injection) throws XMLStreamException {
        Optional<SvgEdgeInfo> svgEdgeInfo = injection.getSvgEdgeInfo();
        if (svgEdgeInfo.isPresent()) {
            drawEdgeInfoOrLabel(writer, svgEdgeInfo.get(), injection.getArrowPoint(),
                injection.getAngle(), injection, this::drawEdgeInfoAsLabel);
        }
    }

    @FunctionalInterface
    private interface EdgeLabelDrawer<E> {
        void draw(XMLStreamWriter writer, SvgEdgeInfo svgEdgeInfo, Point infoCenter, E edge, String edgeLabel, List<String> classes)
            throws XMLStreamException;
    }

    private <E> void drawEdgeInfoOrLabel(XMLStreamWriter writer,
                                         SvgEdgeInfo svgEdgeInfo,
                                         Point point,
                                         double edgeAngle,
                                         E edge,
                                         EdgeLabelDrawer<E> labelDrawer) throws XMLStreamException {
        EdgeInfo edgeInfo = svgEdgeInfo.edgeInfo();
        if (checkIfEdgeInfoIsEmpty(edgeInfo)) {
            return;
        }
        if (edgeInfo.getDirection().isPresent() || edgeInfo.getComponentType().isPresent() || edgeInfo.getLabelB().isPresent() && edgeInfo.getLabelA().isPresent()) {
            drawEdgeInfo(writer, svgEdgeInfo, point, edgeAngle);
        } else {
            String label = edgeInfo.getLabelB().orElse(edgeInfo.getLabelA().orElse(null));
            labelDrawer.draw(writer, svgEdgeInfo, point, edge, label, edgeInfo.getStyleClassesMain());
        }
    }

    private void drawEdgeInfoAsLabel(XMLStreamWriter writer, SvgEdgeInfo svgEdgeInfo, Point infoCenter, BranchEdge edge,
                                     String label, List<String> classes) throws XMLStreamException {
        if (label == null || label.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(ID_ATTRIBUTE, svgEdgeInfo.svgId());
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(infoCenter));

        if (edge.isVisible(BranchEdge.Side.ONE) && edge.isVisible(BranchEdge.Side.TWO)) {
            double edgeEndAngle = edge.getEdgeEndAngle(BranchEdge.Side.ONE);
            drawEdgeMiddleLabel(label, edgeEndAngle, writer, classes);
        } else if (edge.isVisible(BranchEdge.Side.ONE)) {
            drawHalfEdgeLabel(label, edge, BranchEdge.Side.ONE, writer, classes);
        } else {
            drawHalfEdgeLabel(label, edge, BranchEdge.Side.TWO, writer, classes);
        }

        writer.writeEndElement();
    }

    private void drawEdgeInfoAsLabel(XMLStreamWriter writer, SvgEdgeInfo svgEdgeInfo, Point infoCenter,
                                     ThreeWtEdge threeWtEdge, String edgeLabel, List<String> classes) throws XMLStreamException {
        if (edgeLabel == null || edgeLabel.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(ID_ATTRIBUTE, svgEdgeInfo.svgId());
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(infoCenter));

        drawEdgeMiddleLabel(edgeLabel, threeWtEdge.getEdgeAngle(), writer, classes);

        writer.writeEndElement();
    }

    private void drawEdgeInfoAsLabel(XMLStreamWriter writer, SvgEdgeInfo svgEdgeInfo, Point infoCenter,
                                     Injection injection, String edgeLabel, List<String> classes) throws XMLStreamException {
        if (edgeLabel == null || edgeLabel.isEmpty()) {
            return;
        }

        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(ID_ATTRIBUTE, svgEdgeInfo.svgId());
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(infoCenter));

        drawEdgeMiddleLabel(edgeLabel, injection.getAngle(), writer, classes);

        writer.writeEndElement();
    }

    private void drawEdgeInfo(XMLStreamWriter writer, SvgEdgeInfo svgEdgeInfo, Point infoCenter, double edgeAngle) throws XMLStreamException {
        EdgeInfo edgeInfo = svgEdgeInfo.edgeInfo();
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(ID_ATTRIBUTE, svgEdgeInfo.svgId());
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(infoCenter));

        Optional<String> componentType = edgeInfo.getComponentType();
        if (componentType.isPresent()) {
            this.drawComponentOnBranchEdgeMiddle(writer, componentType.get());
        } else {
            drawArrows(writer, edgeInfo, edgeAngle);
        }

        double factor = edgeInfo.getDirectionA().isEmpty() || edgeInfo.getDirectionB().isEmpty() ? 1.0 : svgParameters.getDoubleArrowShiftFactorText();
        Optional<String> labelB = edgeInfo.getLabelB();
        if (labelB.isPresent()) {
            drawLabel(writer, labelB.get(), edgeAngle, true, edgeInfo.getStyleClassesB(), factor);
        }
        Optional<String> labelA = edgeInfo.getLabelA();
        if (labelA.isPresent()) {
            drawLabel(writer, labelA.get(), edgeAngle, false, edgeInfo.getStyleClassesA(), factor);
        }

        writer.writeEndElement();
    }

    private boolean checkIfEdgeInfoIsEmpty(EdgeInfo edgeInfo) {
        return edgeInfo.getLabelB().isEmpty() && edgeInfo.getLabelA().isEmpty() && edgeInfo.getDirection().isEmpty();
    }

    private void drawArrows(XMLStreamWriter writer, EdgeInfo edgeInfo, double edgeAngle) throws XMLStreamException {
        Optional<EdgeInfo.Direction> direction = edgeInfo.getDirection();
        if (direction.isPresent()) {
            Optional<EdgeInfo.Direction> directionA = edgeInfo.getDirectionA();
            Optional<EdgeInfo.Direction> directionB = edgeInfo.getDirectionB();

            if (directionA.isEmpty() || directionB.isEmpty()) {
                drawArrow(writer, edgeAngle, direction.get(), null, edgeInfo.getStyleClassesMain());
            } else {
                drawArrow(writer, edgeAngle, directionB.get(), true, edgeInfo.getStyleClassesB());
                drawArrow(writer, edgeAngle, directionA.get(), false, edgeInfo.getStyleClassesA());
            }
        }
    }

    private void drawArrow(XMLStreamWriter writer, double edgeAngle, EdgeInfo.Direction direction, Boolean externalLabel, List<String> classes) throws XMLStreamException {
        double rotationAngle = edgeAngle + (edgeAngle > Math.PI / 2 ? -3 * Math.PI / 2 : Math.PI / 2);
        writer.writeEmptyElement(PATH_ELEMENT_NAME);

        // Build transform string with both rotation and translation if needed
        String transformValue;
        if (externalLabel != null) {
            // Invert the sign because after rotation, the coordinate systems are inverted
            double shift = svgParameters.getArrowLabelShift() / svgParameters.getDoubleArrowShiftFactorArrows() * (externalLabel ? -1 : 1);
            transformValue = getRotateString(rotationAngle) + " " + getTranslateString(0, shift);
        } else {
            transformValue = getRotateString(rotationAngle);
        }
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, transformValue);

        if (direction == EdgeInfo.Direction.IN) {
            writeStyleClasses(writer, classes, StyleProvider.ARROW_IN_CLASS);
            writer.writeAttribute(PATH_D_ATTRIBUTE, svgParameters.getArrowPathIn());
        } else if (direction == EdgeInfo.Direction.OUT) {
            writeStyleClasses(writer, classes, StyleProvider.ARROW_OUT_CLASS);
            writer.writeAttribute(PATH_D_ATTRIBUTE, svgParameters.getArrowPathOut());
        }
    }

    private void drawLabel(XMLStreamWriter writer, String label, double edgeAngle, boolean externalLabel, List<String> classes, double factor) throws XMLStreamException {
        if (svgParameters.isEdgeInfoAlongEdge()) {
            drawLabelAlongEdge(writer, label, edgeAngle, externalLabel, classes, factor);
        } else {
            drawLabelPerpendicularToEdge(writer, label, edgeAngle, externalLabel, classes, factor);
        }
    }

    private void drawLabelAlongEdge(XMLStreamWriter writer, String label, double edgeAngle, boolean externalLabel, List<String> classes, double factor) throws XMLStreamException {
        boolean textFlipped = Math.cos(edgeAngle) < 0;
        String style = externalLabel == textFlipped ? "text-anchor:end" : null;
        double textAngle = textFlipped ? edgeAngle - Math.PI : edgeAngle;
        double shift = svgParameters.getArrowLabelShift() * factor * (externalLabel ? 1 : -1);
        drawLabel(writer, label, textFlipped ? -shift : shift, style, textAngle, X_ATTRIBUTE, classes);
    }

    private void drawLabelPerpendicularToEdge(XMLStreamWriter writer, String label, double edgeAngle, boolean externalLabel, List<String> classes, double factor) throws XMLStreamException {
        boolean textFlipped = Math.sin(edgeAngle) > 0;
        double textAngle = textFlipped ? -Math.PI / 2 + edgeAngle : Math.PI / 2 + edgeAngle;
        double shift = svgParameters.getArrowLabelShift() * factor;

        // to have a nice compact rendering, shift needs to be adjusted, because of dominant-baseline:middle (text is expected to be a number, hence not below the line)
        double shiftAdjusted = externalLabel == textFlipped ? shift * 1.15 : -shift;

        drawLabel(writer, label, shiftAdjusted, TEXT_ANCHOR_MIDDLE, textAngle, Y_ATTRIBUTE, classes);
    }

    private void drawLabel(XMLStreamWriter writer, String textToDisplay, double shift, String style, double textAngle, String shiftAxis, List<String> classes) throws XMLStreamException {
        writer.writeStartElement(TEXT_ELEMENT_NAME);
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getRotateString(textAngle));
        writeStyleClasses(writer, classes);
        writer.writeAttribute(shiftAxis, getFormattedValue(shift));
        writeStyleAttribute(writer, style);
        writer.writeCharacters(textToDisplay);
        writer.writeEndElement();
    }

    private String getRotateString(double angleRad) {
        return "rotate(" + getFormattedValue(Math.toDegrees(angleRad)) + ")";
    }

    private String getMatrixString(double[] matrix) {
        return "matrix("
                + getFormattedValue(matrix[0]) + "," + getFormattedValue(matrix[1]) + ","
                + getFormattedValue(matrix[2]) + "," + getFormattedValue(matrix[3]) + ","
                + getFormattedValue(matrix[4]) + "," + getFormattedValue(matrix[5]) + ")";
    }

    private double[] getTransformMatrix(double width, double height, double angle, Point center) {
        double centerPosX = center.x();
        double centerPosY = center.y();

        double cosRo = Math.cos(angle);
        double sinRo = Math.sin(angle);
        double cdx = width / 2;
        double cdy = height / 2;

        double e1 = centerPosX - cdx * cosRo + cdy * sinRo;
        double f1 = centerPosY - cdx * sinRo - cdy * cosRo;

        return new double[]{+cosRo, sinRo, -sinRo, cosRo, e1, f1};
    }

    private void draw2WtWinding(XMLStreamWriter writer, BranchEdge edge, BranchEdge.Side side) throws XMLStreamException {
        writer.writeEmptyElement(CIRCLE_ELEMENT_NAME);

        writeStyleClasses(writer, edge.getEdgeStyleInfo(side).styleClasses(), StyleProvider.WINDING_CLASS);
        writeStyleAttribute(writer, edge.getEdgeStyleInfo(side).style());

        List<Point> halfPoints = edge.getPoints(side);
        Point point1 = halfPoints.getLast(); // point near 2wt
        Point point2 = halfPoints.get(halfPoints.size() - 2); // point near voltage level, or control point for loops
        double radius = svgParameters.getTransformerCircleRadius();
        Point circleCenter = point1.atDistance(-radius, point2);
        writer.writeAttribute("cx", getFormattedValue(circleCenter.x()));
        writer.writeAttribute("cy", getFormattedValue(circleCenter.y()));
        writer.writeAttribute(CIRCLE_RADIUS_ATTRIBUTE, getFormattedValue(radius));
    }

    private void drawPstArrow(XMLStreamWriter writer, BranchEdge edge) throws XMLStreamException {
        double arrowSize = 3 * svgParameters.getTransformerCircleRadius();
        double rotationAngle = edge.getEdgeEndAngle(BranchEdge.Side.ONE);

        List<Point> points1 = edge.getPoints1();
        List<Point> points2 = edge.getPoints2();
        Point middle = Point.createMiddlePoint(points1.getLast(), points2.getLast());
        double[] matrix = getTransformMatrix(arrowSize, arrowSize, rotationAngle, middle);

        writer.writeEmptyElement(PATH_ELEMENT_NAME);
        writer.writeAttribute(PATH_D_ATTRIBUTE, getPstArrowPath(arrowSize));
        writer.writeAttribute(TRANSFORM_ATTRIBUTE, getMatrixString(matrix));
        // Carry the voltage-level style classes of both sides
        writeStyleClasses(writer, bothSidesStyleClasses(edge), StyleProvider.PST_ARROW_CLASS);
    }

    private String getPstArrowPath(double arrowSize) {
        String d1 = getFormattedValue(arrowSize); // arrow size
        String dh = getFormattedValue(svgParameters.getPstArrowHeadSize()); // arrow head size
        String d2 = getFormattedValue(arrowSize - svgParameters.getPstArrowHeadSize()); // arrow size without the arrow head
        return String.format("M%s,0 0,%s M%s,0 %s,0 %s,%s", d1, d1, d2, d1, d1, dh);
    }

    private void drawVoltageLevelNodes(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.VOLTAGE_LEVEL_NODES_CLASS);
        for (VoltageLevelNode vlNode : graph.getVoltageLevelNodesStream().filter(VoltageLevelNode::isVisible).toList()) {
            writer.writeStartElement(GROUP_ELEMENT_NAME);
            writer.writeAttribute(TRANSFORM_ATTRIBUTE, getTranslateString(vlNode));
            drawNode(graph, writer, vlNode);
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }

    private void drawHighlightVoltageLevelNodes(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.VOLTAGE_LEVEL_NODES_CLASS);
        for (VoltageLevelNode vlNode : graph.getVoltageLevelNodesStream().filter(VoltageLevelNode::isVisible).toList()) {
            drawHighlightedNode(writer, vlNode);
        }
        writer.writeEndElement();
    }

    private void drawHighlightedNode(XMLStreamWriter writer, VoltageLevelNode vlNode) throws XMLStreamException {
        writer.writeStartElement(USE_ELEMENT_NAME);
        writer.writeAttribute(HREF_ATTRIBUTE, "#" + getPrefixedId(vlNode.getSvgId()));
        writeStyleClasses(writer, vlNode.getHighlightStyleClasses());
        writer.writeEndElement();
    }

    private void drawTextNodes(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.TEXT_NODES_CLASS);
        for (Pair<VoltageLevelNode, TextNode> nodePair : graph.getVoltageLevelTextPairs()) {
            writeTextNode(writer, nodePair.getFirst(), nodePair.getSecond());
        }
        writer.writeEndElement();
    }

    private String getTranslateString(Node node) {
        return getTranslateString(node.getPosition());
    }

    private String getTranslateString(Point point) {
        return getTranslateString(point.x(), point.y());
    }

    private String getTranslateString(double x, double y) {
        return "translate(" + getFormattedValue(x) + "," + getFormattedValue(y) + ")";
    }

    private void writeTextNode(XMLStreamWriter writer, VoltageLevelNode vlNode, TextNode textNode) throws XMLStreamException {
        writer.writeStartElement(FOREIGN_OBJECT_ELEMENT_NAME);
        writeId(writer, textNode);
        writer.writeAttribute(Y_ATTRIBUTE, getFormattedValue(textNode.getY()));
        writer.writeAttribute(X_ATTRIBUTE, getFormattedValue(textNode.getX()));

        // width and height cannot be set to auto, and the object is of width and height 0 if not specified
        // using a fixed size of 1x1 and CSS {overflow: visible} to display it
        writer.writeAttribute(HEIGHT_ATTRIBUTE, "1");
        writer.writeAttribute(WIDTH_ATTRIBUTE, "1");

        writeDetailedTextNode(writer, vlNode);
        writer.writeEndElement();
    }

    private void writeDetailedTextNode(XMLStreamWriter writer, VoltageLevelNode vlNode) throws XMLStreamException {
        writer.writeStartElement("", DIV_ELEMENT_NAME, XHTML_NAMESPACE_URI);
        writer.writeDefaultNamespace(XHTML_NAMESPACE_URI);
        writeStyleClasses(writer, vlNode.getStyleClasses(), StyleProvider.LABEL_BOX_CLASS);

        writeLines(vlNode.getLegendHeader(), writer);
        writeBusNodeLegend(writer, vlNode);
        writeLines(vlNode.getLegendFooter(), writer);

        writer.writeEndElement();
    }

    private void writeLines(List<String> lines, XMLStreamWriter writer) throws XMLStreamException {
        for (String line : lines) {
            writer.writeStartElement(DIV_ELEMENT_NAME);
            writer.writeCharacters(line);
            writer.writeEndElement();
        }
    }

    private void writeBusNodeLegend(XMLStreamWriter writer, VoltageLevelNode vlNode) throws XMLStreamException {
        for (BusNode busNode : vlNode.getBusNodes()) {
            if (StringUtils.isEmpty(busNode.getLegend())) {
                continue;
            }
            writer.writeStartElement(DIV_ELEMENT_NAME);
            writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.BUS_DESCR_CLASS);

            writer.writeStartElement(SPAN_ELEMENT_NAME);

            writeStyleClasses(writer, busNode.getStyleClasses(), StyleProvider.LEGEND_SQUARE_CLASS);
            writeStyleAttribute(writer, busNode.getStyle());
            writer.writeEndElement();

            writer.writeCharacters(busNode.getLegend());
            writer.writeEndElement();
        }
    }

    private void drawNode(Graph graph, XMLStreamWriter writer, VoltageLevelNode vlNode) throws XMLStreamException {
        writeId(writer, vlNode);
        writeStyleClasses(writer, vlNode.getStyleClasses());
        insertName(writer, vlNode::getName);

        double nodeOuterRadius = RadiusUtils.getVoltageLevelCircleRadius(vlNode, svgParameters);

        if (vlNode.hasUnknownBusNode()) {
            writer.writeEmptyElement(CIRCLE_ELEMENT_NAME);
            writeStyleClasses(writer, graph.getUnknownBusStyleClasses());
            writeStyleAttribute(writer, graph.getUnknownBusStyle());
            writer.writeAttribute(CIRCLE_RADIUS_ATTRIBUTE, getFormattedValue(nodeOuterRadius + svgParameters.getUnknownBusNodeExtraRadius()));
        }

        List<Edge> traversingEdges = new ArrayList<>();
        List<Injection> traversingInjections = new ArrayList<>();

        for (BusNode busNode : vlNode.getBusNodes()) {
            double busInnerRadius = RadiusUtils.getBusAnnulusInnerRadius(busNode, vlNode, svgParameters);
            double busOuterRadius = RadiusUtils.getBusAnnulusOuterRadius(busNode, vlNode, svgParameters);
            if (busInnerRadius == 0) {
                if (busNode instanceof BoundaryBusNode) {
                    // Boundary nodes are always at side two of a boundary line edge, boundary line is its only edge
                    double edgeStartAngle = getEdgeStartAngle(graph.getBusEdges(busNode).iterator().next(), BranchEdge.Side.TWO);
                    drawBoundarySemicircle(writer, busOuterRadius, edgeStartAngle);
                } else {
                    writer.writeEmptyElement(CIRCLE_ELEMENT_NAME);
                    writer.writeAttribute(CIRCLE_RADIUS_ATTRIBUTE, getFormattedValue(busOuterRadius));
                }
            } else {
                writer.writeEmptyElement(PATH_ELEMENT_NAME);
                String path = getFragmentedAnnulusPath(busInnerRadius, busOuterRadius, traversingEdges, traversingInjections, graph, vlNode, busNode);
                writer.writeAttribute(PATH_D_ATTRIBUTE, path);
            }
            writeId(writer, busNode);

            writeStyleClasses(writer, busNode.getStyleClasses(), StyleProvider.BUSNODE_CLASS);
            writeStyleAttribute(writer, busNode.getStyle());

            traversingEdges.addAll(graph.getBusEdges(busNode));
            traversingInjections.addAll(busNode.getInjections());
        }
    }

    private void drawBoundarySemicircle(XMLStreamWriter writer, double radius, double edgeStartAngle) throws XMLStreamException {
        writer.writeEmptyElement(PATH_ELEMENT_NAME);
        double startAngle = -Math.PI / 2 + edgeStartAngle;
        String semiCircle = "M" + getCirclePath(radius, startAngle, startAngle + Math.PI, true);
        writer.writeAttribute(PATH_D_ATTRIBUTE, semiCircle);
    }

    private String getFragmentedAnnulusPath(double innerRadius, double outerRadius, List<Edge> traversingBusEdges, List<Injection> traversingInjections,
                                            Graph graph, VoltageLevelNode vlNode, BusNode busNode) {
        if (traversingBusEdges.isEmpty() && traversingInjections.isEmpty()) {
            String path = "M" + getCirclePath(outerRadius, 0, Math.PI, true)
                    + " M" + getCirclePath(outerRadius, Math.PI, 0, true);
            if (innerRadius > 0) { // going the other way around (counter-clockwise) to subtract the inner circle
                path += "M" + getCirclePath(innerRadius, 0, Math.PI, false)
                        + "M" + getCirclePath(innerRadius, Math.PI, 0, false);
            }
            return path;
        }

        List<Double> angles = createTraversingEdgesAnglesList(traversingBusEdges, graph, vlNode, busNode);
        traversingInjections.forEach(ti -> angles.add(ti.getAngle()));
        Collections.sort(angles);

        // adding first angle to close the circle annulus, and adding 360° to keep the list ordered
        angles.add(angles.getFirst() + 2 * Math.PI);

        double halfWidth = svgParameters.getNodeHollowWidth() / 2;
        double deltaAngle0 = halfWidth / outerRadius;
        double deltaAngle1 = halfWidth / innerRadius;

        StringBuilder path = new StringBuilder();
        for (int i = 0; i < angles.size() - 1; i++) {
            double outerArcStart = angles.get(i) + deltaAngle0;
            double outerArcEnd = angles.get(i + 1) - deltaAngle0;
            double innerArcStart = angles.get(i + 1) - deltaAngle1;
            double innerArcEnd = angles.get(i) + deltaAngle1;
            if (outerArcEnd > outerArcStart && innerArcEnd < innerArcStart) {
                path.append("M").append(getCirclePath(outerRadius, outerArcStart, outerArcEnd, true))
                        .append(" L").append(getCirclePath(innerRadius, innerArcStart, innerArcEnd, false))
                        .append(" Z ");
            }
        }

        return path.toString();
    }

    private List<Double> createTraversingEdgesAnglesList(List<Edge> traversingBusEdges, Graph graph, VoltageLevelNode vlNode, BusNode busNode) {
        List<Double> angles = new ArrayList<>(traversingBusEdges.size());
        for (Edge edge : traversingBusEdges) {
            Node node1 = graph.getNode1(edge);
            Node node2 = graph.getNode2(edge);
            if (node1 == node2) {
                // For looping edges we need to consider the two angles
                if (isBusNodeDrawn(graph.getBusGraphNode1(edge), busNode)) {
                    angles.add(getEdgeStartAngle(edge, BranchEdge.Side.ONE));
                }
                if (isBusNodeDrawn(graph.getBusGraphNode2(edge), busNode)) {
                    angles.add(getEdgeStartAngle(edge, BranchEdge.Side.TWO));
                }
            } else {
                angles.add(getEdgeStartAngle(edge, node1 == vlNode ? BranchEdge.Side.ONE : BranchEdge.Side.TWO));
            }
        }
        return angles;
    }

    private boolean isBusNodeDrawn(Node busGraphNode, BusNode busNodeCurrentlyDrawn) {
        if (busGraphNode == BusNode.UNKNOWN) {
            return false;
        }
        if (busGraphNode instanceof BusNode busGraphBusNode) {
            return busGraphBusNode.getRingIndex() < busNodeCurrentlyDrawn.getRingIndex();
        }
        return true;
    }

    private double getEdgeStartAngle(Edge edge, BranchEdge.Side side) {
        if (edge instanceof ThreeWtEdge) {
            return ((ThreeWtEdge) edge).getEdgeAngle();
        } else if (edge instanceof BranchEdge) {
            return ((BranchEdge) edge).getEdgeStartAngle(side);
        }
        return 0;
    }

    private String getCirclePath(double radius, double angleStart, double angleEnd, boolean clockWise) {
        double arcAngle = angleEnd - angleStart;
        double xStart = radius * Math.cos(angleStart);
        double yStart = radius * Math.sin(angleStart);
        double xEnd = radius * Math.cos(angleEnd);
        double yEnd = radius * Math.sin(angleEnd);
        int largeArc = Math.abs(arcAngle) > Math.PI ? 1 : 0;
        return String.format(Locale.US, "%.3f,%.3f A%.3f,%.3f %.3f %d %d %.3f,%.3f",
                xStart, yStart, radius, radius, Math.toDegrees(arcAngle), largeArc, clockWise ? 1 : 0, xEnd, yEnd);
    }

    private void insertName(XMLStreamWriter writer, Supplier<Optional<String>> getName) throws XMLStreamException {
        if (svgParameters.isInsertNameDesc()) {
            Optional<String> nodeName = getName.get();
            if (nodeName.isPresent()) {
                writer.writeStartElement(DESCRIPTION_ATTRIBUTE);
                writer.writeCharacters(nodeName.get());
                writer.writeEndElement();
            }
        }
    }

    private void drawTextEdges(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement(GROUP_ELEMENT_NAME);
        writer.writeAttribute(CLASS_ATTRIBUTE, StyleProvider.TEXT_EDGES_CLASS);
        for (TextEdge edge : graph.getTextEdges()) {
            drawTextEdge(writer, edge);
        }
        writer.writeEndElement();
    }

    private void drawTextEdge(XMLStreamWriter writer, TextEdge edge) throws XMLStreamException {
        writer.writeEmptyElement(POLYLINE_ELEMENT_NAME);
        writeId(writer, edge);
        List<Point> points = edge.getPoints();
        String lineFormatted1 = points.stream()
                .map(point -> getFormattedValue(point.x()) + "," + getFormattedValue(point.y()))
                .collect(Collectors.joining(" "));
        writer.writeAttribute(POINTS_ATTRIBUTE, lineFormatted1);
    }

    private void writeStyleClasses(XMLStreamWriter writer, String... additionalClasses) throws XMLStreamException {
        writeStyleClasses(writer, Collections.emptyList(), additionalClasses);
    }

    private void writeStyleClasses(XMLStreamWriter writer, List<String> edgeStyleClasses, String... additionalClasses) throws XMLStreamException {
        if (edgeStyleClasses.isEmpty() && additionalClasses.length == 0) {
            return;
        }
        List<String> allClasses = new ArrayList<>(edgeStyleClasses);
        allClasses.addAll(Arrays.asList(additionalClasses));
        writer.writeAttribute(CLASS_ATTRIBUTE, String.join(" ", allClasses));
    }

    private void writeStyleAttribute(XMLStreamWriter writer, String style) throws XMLStreamException {
        if (!StringUtils.isEmpty(style)) {
            writer.writeAttribute(STYLE_ATTRIBUTE, style);
        }
    }

    private void writeId(XMLStreamWriter writer, Identifiable identifiable) throws XMLStreamException {
        writer.writeAttribute(ID_ATTRIBUTE, getPrefixedId(identifiable.getSvgId()));
    }

    private void addSvgRoot(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        writer.writeStartElement("", SVG_ROOT_ELEMENT_NAME, SVG_NAMESPACE_URI);
        if (svgParameters.isSvgWidthAndHeightAdded()) {
            double[] diagramDimension = getDiagramDimensions(graph);
            writer.writeAttribute(WIDTH_ATTRIBUTE, getFormattedValue(diagramDimension[0]));
            writer.writeAttribute(HEIGHT_ATTRIBUTE, getFormattedValue(diagramDimension[1]));
        }
        writer.writeAttribute(VIEW_BOX_ATTRIBUTE, getViewBoxValue(graph));
        writer.writeDefaultNamespace(SVG_NAMESPACE_URI);
    }

    private double[] getDiagramDimensions(Graph graph) {
        double width = getDiagramWidth(graph);
        double height = getDiagramHeight(graph);
        double scale = switch (svgParameters.getSizeConstraint()) {
            case FIXED_WIDTH -> svgParameters.getFixedWidth() / width;
            case FIXED_HEIGHT -> svgParameters.getFixedHeight() / height;
            case FIXED_SCALE -> svgParameters.getFixedScale();
            default -> 1;
        };
        return new double[] {width * scale, height * scale};
    }

    private double getDiagramHeight(Graph graph) {
        Padding diagramPadding = svgParameters.getDiagramPadding();
        return graph.getHeight() + diagramPadding.getTop() + diagramPadding.getBottom();
    }

    private double getDiagramWidth(Graph graph) {
        Padding diagramPadding = svgParameters.getDiagramPadding();
        return graph.getWidth() + diagramPadding.getLeft() + diagramPadding.getRight();
    }

    private String getViewBoxValue(Graph graph) {
        Padding diagramPadding = svgParameters.getDiagramPadding();
        return getFormattedValue(graph.getMinX() - diagramPadding.getLeft()) + " "
                + getFormattedValue(graph.getMinY() - diagramPadding.getTop()) + " "
                + getFormattedValue(getDiagramWidth(graph)) + " " + getFormattedValue(getDiagramHeight(graph));
    }

    private void addStyle(Graph graph, XMLStreamWriter writer) throws XMLStreamException {
        switch (svgParameters.getCssLocation()) {
            case INSERTED_IN_SVG:
                writer.writeStartElement(STYLE_ELEMENT_NAME);
                String cssContent = CssUtil.getFilesContent(graph.getCssUrls())
                        + CssUtil.getFilesContent(componentLibrary.getCssUrls());
                writer.writeCData(cssContent);
                writer.writeEndElement();
                break;
            case EXTERNAL_IMPORTED:
                writer.writeStartElement(STYLE_ELEMENT_NAME);
                String cssImports = CssUtil.getImportCssString(graph.getCssFilenames())
                        + CssUtil.getImportCssString(componentLibrary.getCssFilenames());
                writer.writeCharacters(cssImports);
                writer.writeEndElement();
                break;
            case EXTERNAL_NO_IMPORT:
                // nothing to do
                break;
        }
    }

    private static String getFormattedValue(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    public String getPrefixedId(String id) {
        return svgParameters.getSvgPrefix() + id;
    }
}
