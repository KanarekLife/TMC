package tmc;

import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.style.Style;
import org.geotools.data.DataUtilities;
import org.geotools.feature.DefaultFeatureCollection;
import org.geotools.feature.simple.SimpleFeatureBuilder;
import org.geotools.map.FeatureLayer;
import org.geotools.map.MapContent;
import org.geotools.styling.SLD;
import org.geotools.swing.action.InfoAction;
import org.geotools.swing.action.NoToolAction;
import org.geotools.swing.action.PanAction;
import org.geotools.swing.action.ResetAction;
import org.geotools.swing.action.ZoomInAction;
import org.geotools.swing.action.ZoomOutAction;
import org.geotools.swing.control.JMapStatusBar;
import org.geotools.swing.tool.ScrollWheelTool;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import javax.swing.Action;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.awt.BorderLayout;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

public class OsmMapApp {

    static final String OSM_URL =
            "https://api.openstreetmap.org/api/0.6/map?bbox=18.602856,54.320462,18.607562,54.323349";

    static final GeometryFactory GF = new GeometryFactory();

    static class Way {
        final List<Long> refs = new ArrayList<>();
        final Map<String, String> tags = new HashMap<>();
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("org.geotools.referencing.forceXY", "true");

        var map = buildMap(fetchOsm());

        SwingUtilities.invokeLater(() -> showFrame(map));
        new CountDownLatch(1).await();
    }

    static void showFrame(MapContent map) {
        var pane = new StableMapPane(map);
        pane.setBackground(Color.WHITE);
        pane.setDisplayArea(map.getMaxBounds());
        pane.addMouseListener(new ScrollWheelTool(pane));

        var toolBar = new JToolBar();
        toolBar.setFloatable(false);
        var cursorTools = new ButtonGroup();
        for (var a : List.<Action>of(
                new NoToolAction(pane), new ZoomInAction(pane),
                new ZoomOutAction(pane), new PanAction(pane))) {
            var b = new JButton(a);
            toolBar.add(b);
            cursorTools.add(b);
        }
        toolBar.addSeparator();
        toolBar.add(new JButton(new ResetAction(pane)));
        toolBar.add(new JButton(new InfoAction(pane)));

        var frame = new JFrame("OSM Gdansk fragment");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.add(toolBar, BorderLayout.NORTH);
        frame.add(pane, BorderLayout.CENTER);
        frame.add(JMapStatusBar.createDefaultStatusBar(pane), BorderLayout.SOUTH);
        frame.setSize(1000, 750);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    static MapContent buildMap(String xml) throws Exception {
        var nodes = new HashMap<Long, double[]>();
        var ways = new ArrayList<Way>();
        parseOsm(xml, nodes, ways);

        var pointType = DataUtilities.createType("Location", "location:Point:srid=4326");
        var lineType  = DataUtilities.createType("Lamana",   "lamana:LineString:srid=4326");
        var polyType  = DataUtilities.createType("Budynek",  "ksztalt:Polygon:srid=4326");

        var points   = new DefaultFeatureCollection("points", pointType);
        var lines    = new DefaultFeatureCollection("lines", lineType);
        var polygons = new DefaultFeatureCollection("polys", polyType);

        var pb = new SimpleFeatureBuilder(pointType);
        for (var ll : nodes.values()) {
            pb.add(GF.createPoint(new Coordinate(ll[1], ll[0])));
            points.add(pb.buildFeature(null));
        }

        var lb = new SimpleFeatureBuilder(lineType);
        var bb = new SimpleFeatureBuilder(polyType);
        for (var w : ways) {
            if (w.refs.size() < 2) continue;
            var coords = new Coordinate[w.refs.size()];
            var missing = false;
            for (var i = 0; i < w.refs.size(); i++) {
                var ll = nodes.get(w.refs.get(i));
                if (ll == null) { missing = true; break; }
                coords[i] = new Coordinate(ll[1], ll[0]);
            }
            if (missing) continue;

            var closed = w.refs.get(0).equals(w.refs.get(w.refs.size() - 1));
            var building = "yes".equals(w.tags.get("building"));
            if (building && closed && coords.length >= 4) {
                var ring = GF.createLinearRing(coords);
                bb.add(GF.createPolygon(ring));
                polygons.add(bb.buildFeature(null));
            } else {
                lb.add(GF.createLineString(coords));
                lines.add(lb.buildFeature(null));
            }
        }

        var polyStyle  = SLD.createPolygonStyle(Color.BLACK, new Color(120, 200, 120), 0.7f);
        var lineStyle  = SLD.createLineStyle(Color.BLUE, 1.5f);
        var pointStyle = SLD.createPointStyle("Circle", Color.RED, Color.RED, 0.8f, 4.0f);

        var map = new MapContent();
        map.setTitle("OSM Gdansk fragment");
        map.addLayer(new FeatureLayer(polygons, polyStyle));
        map.addLayer(new FeatureLayer(lines, lineStyle));
        map.addLayer(new FeatureLayer(points, pointStyle));
        return map;
    }

    static String fetchOsm() throws Exception {
        var req = HttpRequest.newBuilder(URI.create(OSM_URL))
                .header("User-Agent", "TMC03-Lab/1.0 (educational)")
                .GET().build();
        var resp = HttpClient.newHttpClient()
                .send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new RuntimeException("OSM API returned " + resp.statusCode());
        }
        return resp.body();
    }

    static void parseOsm(String xml, Map<Long, double[]> nodes, List<Way> ways) throws Exception {
        var parser = SAXParserFactory.newInstance().newSAXParser();
        parser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                new DefaultHandler() {
                    Way currentWay;

                    @Override
                    public void startElement(String uri, String localName, String qName, Attributes a) {
                        switch (qName) {
                            case "node" -> {
                                var id = Long.parseLong(a.getValue("id"));
                                var lat = Double.parseDouble(a.getValue("lat"));
                                var lon = Double.parseDouble(a.getValue("lon"));
                                nodes.put(id, new double[]{lat, lon});
                            }
                            case "way" -> currentWay = new Way();
                            case "nd" -> {
                                if (currentWay != null) currentWay.refs.add(Long.parseLong(a.getValue("ref")));
                            }
                            case "tag" -> {
                                if (currentWay != null) currentWay.tags.put(a.getValue("k"), a.getValue("v"));
                            }
                        }
                    }

                    @Override
                    public void endElement(String uri, String localName, String qName) {
                        if ("way".equals(qName) && currentWay != null) {
                            ways.add(currentWay);
                            currentWay = null;
                        }
                    }
                });
    }
}
