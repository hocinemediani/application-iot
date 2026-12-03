package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.LatLon;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class PolygonVertexEditorTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final LatLon ORIGIN = new LatLon(0.0, 0.0);

    @Test
    public void exposesInitialPolygon() {
        GeoPolygon square = square();
        PolygonVertexEditor editor = new PolygonVertexEditor(square, GameConfig.defaults());

        assertEquals(square.getVertices(), editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void buildsPolygonFromSimplifiedTrace() {
        PolygonVertexEditor editor = PolygonVertexEditor.fromTrace(
                squareVertices(), GameConfig.defaults());

        assertEquals(squareVertices(), editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void rejectsInvalidInitialTrace() {
        GameConfig config = GameConfig.defaults();

        assertThrows(IllegalArgumentException.class,
                () -> PolygonVertexEditor.fromTrace(null, config));
        assertThrows(IllegalArgumentException.class,
                () -> PolygonVertexEditor.fromTrace(Arrays.asList(ORIGIN, north(10.0)), config));
        assertThrows(IllegalArgumentException.class,
                () -> PolygonVertexEditor.fromTrace(Arrays.asList(ORIGIN, null, north(10.0)), config));
        assertThrows(IllegalArgumentException.class,
                () -> PolygonVertexEditor.fromTrace(
                        Arrays.asList(ORIGIN, north(40.0), east(ORIGIN, 40.0), ORIGIN), config));
        assertThrows(IllegalArgumentException.class,
                () -> PolygonVertexEditor.fromTrace(
                        Arrays.asList(ORIGIN, north(40.0), east(ORIGIN, 40.0),
                                east(north(40.0), 40.0)), config));
    }

    @Test
    public void moveVertexAppliesAndKeepsOrder() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon moved = westOf(vertices.get(1), 10.0);

        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, moved));
        assertEquals(Arrays.asList(vertices.get(0), moved, vertices.get(2), vertices.get(3)),
                editor.getPolygon().getVertices());
        assertTrue(editor.canUndo());
    }

    @Test
    public void moveVertexRejectsDuplicateVertex() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());

        assertEquals(VertexEditResult.DUPLICATE_VERTEX,
                editor.moveVertex(2, east(vertices.get(0), 0.2)));
        assertEquals(vertices, editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void moveVertexRejectsSelfIntersection() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon crossing = east(north(50.0), 60.0);

        assertEquals(VertexEditResult.SELF_INTERSECTION, editor.moveVertex(1, crossing));
        assertEquals(vertices, editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void moveVertexRejectsDegeneratePolygon() {
        LatLon a = ORIGIN;
        LatLon b = north(40.0);
        LatLon c = east(a, 40.0);
        GeoPolygon triangle = new GeoPolygon(
                Arrays.asList(a, b, c), 3, 0.5, EARTH_RADIUS_M);
        PolygonVertexEditor editor = new PolygonVertexEditor(triangle, GameConfig.defaults());

        assertEquals(VertexEditResult.DEGENERATE, editor.moveVertex(2, north(20.0)));
    }

    @Test
    public void addVertexInsertsAtIndex() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon inserted = east(north(50.0), 20.0);

        assertEquals(VertexEditResult.APPLIED, editor.addVertex(2, inserted));
        assertEquals(Arrays.asList(vertices.get(0), vertices.get(1), inserted,
                vertices.get(2), vertices.get(3)), editor.getPolygon().getVertices());
    }

    @Test
    public void addVertexAppendsAtEnd() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon appended = southOf(vertices.get(3), 10.0);

        assertEquals(VertexEditResult.APPLIED, editor.addVertex(4, appended));
        assertEquals(Arrays.asList(vertices.get(0), vertices.get(1), vertices.get(2),
                vertices.get(3), appended), editor.getPolygon().getVertices());
    }

    @Test
    public void addVertexRejectsDuplicateVertex() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());

        assertEquals(VertexEditResult.DUPLICATE_VERTEX,
                editor.addVertex(4, east(vertices.get(0), 0.2)));
        assertEquals(vertices, editor.getPolygon().getVertices());
    }

    @Test
    public void addVertexRejectsSelfIntersection() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon crossing = westOf(north(20.0), 10.0);

        assertEquals(VertexEditResult.SELF_INTERSECTION, editor.addVertex(2, crossing));
        assertEquals(vertices, editor.getPolygon().getVertices());
    }

    @Test
    public void removeVertexApplies() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());

        assertEquals(VertexEditResult.APPLIED, editor.removeVertex(2));
        assertEquals(Arrays.asList(vertices.get(0), vertices.get(1), vertices.get(3)),
                editor.getPolygon().getVertices());
        assertTrue(editor.canUndo());
    }

    @Test
    public void removeVertexRejectsBelowMinimum() {
        LatLon a = ORIGIN;
        LatLon b = north(40.0);
        LatLon c = east(a, 40.0);
        GeoPolygon triangle = new GeoPolygon(
                Arrays.asList(a, b, c), 3, 0.5, EARTH_RADIUS_M);
        PolygonVertexEditor editor = new PolygonVertexEditor(triangle, GameConfig.defaults());

        assertEquals(VertexEditResult.MIN_VERTICES, editor.removeVertex(0));
        assertEquals(3, editor.getPolygon().getVertices().size());
    }

    @Test
    public void undoRestoresPreviousPolygons() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon firstMove = westOf(vertices.get(1), 10.0);
        LatLon secondMove = westOf(vertices.get(1), 20.0);

        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, firstMove));
        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, secondMove));
        assertTrue(editor.canUndo());

        assertTrue(editor.undo());
        assertEquals(Arrays.asList(vertices.get(0), firstMove, vertices.get(2), vertices.get(3)),
                editor.getPolygon().getVertices());

        assertTrue(editor.undo());
        assertEquals(vertices, editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
        assertFalse(editor.undo());
    }

    @Test
    public void failedEditDoesNotCreateUndoStep() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());
        LatLon moved = westOf(vertices.get(1), 10.0);

        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, moved));
        assertEquals(VertexEditResult.DUPLICATE_VERTEX,
                editor.moveVertex(2, east(vertices.get(0), 0.2)));
        assertTrue(editor.undo());
        assertEquals(vertices, editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void undoDisabledDoesNotRecordHistory() {
        GameConfig config = new GameConfig.Builder()
                .setCartographyUndoEnabled(false)
                .build();
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), config);

        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, westOf(vertices.get(1), 10.0)));
        assertFalse(editor.canUndo());
        assertFalse(editor.undo());
    }

    @Test
    public void noOpMoveIsAppliedWithoutHistory() {
        List<LatLon> vertices = squareVertices();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());

        assertEquals(VertexEditResult.APPLIED, editor.moveVertex(1, vertices.get(1)));
        assertEquals(vertices, editor.getPolygon().getVertices());
        assertFalse(editor.canUndo());
    }

    @Test
    public void usesConfiguredMinimumVertexDistance() {
        GameConfig config = new GameConfig.Builder()
                .setMinVertexDistanceM(5.0)
                .build();
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), config);

        assertEquals(VertexEditResult.DUPLICATE_VERTEX,
                editor.moveVertex(2, east(ORIGIN, 4.0)));
    }

    @Test
    public void rejectsNullAndOutOfRangeArguments() {
        PolygonVertexEditor editor = new PolygonVertexEditor(square(), GameConfig.defaults());

        assertThrows(IllegalArgumentException.class, () -> editor.moveVertex(0, null));
        assertThrows(IllegalArgumentException.class, () -> editor.addVertex(0, null));
        assertThrows(IllegalArgumentException.class, () -> editor.moveVertex(-1, north(1.0)));
        assertThrows(IllegalArgumentException.class, () -> editor.moveVertex(4, north(1.0)));
        assertThrows(IllegalArgumentException.class, () -> editor.addVertex(-1, north(1.0)));
        assertThrows(IllegalArgumentException.class, () -> editor.addVertex(5, north(1.0)));
        assertThrows(IllegalArgumentException.class, () -> editor.removeVertex(-1));
        assertThrows(IllegalArgumentException.class, () -> editor.removeVertex(4));
    }

    @Test
    public void rejectsNullDependenciesAndRadiusMismatch() {
        assertThrows(IllegalArgumentException.class,
                () -> new PolygonVertexEditor(null, GameConfig.defaults()));
        assertThrows(IllegalArgumentException.class,
                () -> new PolygonVertexEditor(square(), null));

        GeoPolygon otherRadius = new GeoPolygon(
                squareVertices(), 3, 0.5, EARTH_RADIUS_M + 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> new PolygonVertexEditor(otherRadius, GameConfig.defaults()));
    }

    private static GeoPolygon square() {
        return new GeoPolygon(squareVertices(), 3, 0.5, EARTH_RADIUS_M);
    }

    private static List<LatLon> squareVertices() {
        LatLon a = ORIGIN;
        LatLon b = north(40.0);
        LatLon c = east(b, 40.0);
        LatLon d = east(a, 40.0);
        return Arrays.asList(a, b, c, d);
    }

    private static LatLon north(double distanceM) {
        return GeoMath.destination(ORIGIN, 0.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon east(LatLon from, double distanceM) {
        return GeoMath.destination(from, 90.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon westOf(LatLon from, double distanceM) {
        return GeoMath.destination(from, 270.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon southOf(LatLon from, double distanceM) {
        return GeoMath.destination(from, 180.0, distanceM, EARTH_RADIUS_M);
    }
}
