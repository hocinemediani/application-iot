package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.PlayArea;
import com.example.ghostradar.domain.sensors.GpsSample;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CartographySessionTest {

    private static final GameConfig CONFIG = GameConfig.defaults();
    private static final double EARTH_RADIUS_M = CONFIG.getEarthRadiusM();
    private static final long NANOS_PER_MS = 1_000_000L;

    @Test
    public void acceptsGpsOnlyWhileRecording() {
        CartographySession session = new CartographySession(CONFIG);

        assertFalse(session.acceptGps(gps(0.0, 0.0, 0L)));
        session.startRecording();
        assertTrue(session.acceptGps(gps(0.0, 0.0, 0L)));
        assertEquals(1, session.getTrace().size());
        session.stopRecording();
        assertFalse(session.acceptGps(gps(0.0, 0.001, 1_000L)));
        assertEquals(1, session.getTrace().size());
    }

    @Test
    public void startRecordingClearsPreviousTraceAndEdition() {
        CartographySession session = loadedSession(squareArea());
        session.startRecording();

        assertFalse(session.hasPolygon());
        assertTrue(session.getTrace().isEmpty());

        session.acceptGps(gps(0.0, 0.0, 0L));
        session.acceptGps(gps(0.0, 0.001, 4_000L));
        session.acceptGps(gps(0.001, 0.001, 8_000L));
        assertEquals(CartographySession.PolygonBuildResult.COMPLETED,
                session.finishRecording());
        assertTrue(session.hasPolygon());
    }

    @Test
    public void finishRecordingSimplifiesTrace() {
        CartographySession session = new CartographySession(CONFIG);
        session.startRecording();
        long timestampMs = 0L;
        for (LatLon point : squareWithEdgeMidpoints()) {
            assertTrue(session.acceptGps(gps(point, timestampMs)));
            timestampMs += 3_000L;
        }

        assertEquals(CartographySession.PolygonBuildResult.COMPLETED,
                session.finishRecording());
        assertEquals(4, session.getPolygon().getVertices().size());
        assertFalse(session.isRecording());
    }

    @Test
    public void finishRecordingRejectsTooFewPoints() {
        CartographySession session = new CartographySession(CONFIG);
        session.startRecording();
        session.acceptGps(gps(0.0, 0.0, 0L));
        session.acceptGps(gps(0.0, 0.001, 4_000L));

        assertEquals(CartographySession.PolygonBuildResult.MIN_VERTICES,
                session.finishRecording());
        assertFalse(session.hasPolygon());
        assertFalse(session.isRecording());
    }

    @Test
    public void finishRecordingRejectsDegenerateTrace() {
        CartographySession session = new CartographySession(CONFIG);
        session.startRecording();
        session.acceptGps(gps(0.0, 0.0, 0L));
        session.acceptGps(gps(0.0, 0.001, 4_000L));
        session.acceptGps(gps(0.0, 0.002, 8_000L));

        assertEquals(CartographySession.PolygonBuildResult.INVALID_POLYGON,
                session.finishRecording());
        assertFalse(session.hasPolygon());
    }

    @Test
    public void moveRemoveAndUndoRequirePolygon() {
        CartographySession session = new CartographySession(CONFIG);

        assertThrows(IllegalStateException.class,
                () -> session.moveVertex(0, new LatLon(0.0, 0.0)));
        assertThrows(IllegalStateException.class,
                () -> session.removeVertex(0));
        assertFalse(session.undo());
    }

    @Test
    public void editsVerticesAndUndoes() {
        CartographySession session = loadedSession(squareArea());
        LatLon moved = new LatLon(0.0, 0.0015);

        assertEquals(VertexEditResult.APPLIED, session.moveVertex(1, moved));
        assertEquals(moved, session.getPolygon().getVertices().get(1));
        assertTrue(session.canUndo());

        assertTrue(session.undo());
        assertEquals(squareVertices().get(1), session.getPolygon().getVertices().get(1));
    }

    @Test
    public void addVertexUsesNearestBoundaryPoint() {
        CartographySession session = loadedSession(squareArea());

        VertexEditResult result = session.addVertexOnNearestEdge(
                new LatLon(0.0, 0.0016));

        assertEquals(VertexEditResult.APPLIED, result);
        assertEquals(5, session.getPolygon().getVertices().size());
        LatLon inserted = session.getPolygon().getVertices().get(2);
        assertEquals(0.0, inserted.getLatitude(), 1e-9);
        assertEquals(0.001, inserted.getLongitude(), 1e-9);
    }

    @Test
    public void removeVertexDelegatesToEditor() {
        CartographySession session = loadedSession(squareArea());

        assertEquals(VertexEditResult.APPLIED, session.removeVertex(0));
        assertEquals(3, session.getPolygon().getVertices().size());
    }

    @Test
    public void findVertexIndexUsesMetricTolerance() {
        CartographySession session = loadedSession(squareArea());

        assertEquals(1, session.findVertexIndex(
                new LatLon(0.0, 0.0011), 20.0));
        assertEquals(-1, session.findVertexIndex(
                new LatLon(0.0, 0.0030), 20.0));
        assertThrows(IllegalArgumentException.class,
                () -> session.findVertexIndex(null, 20.0));
        assertThrows(IllegalArgumentException.class,
                () -> session.findVertexIndex(new LatLon(0.0, 0.0), -1.0));
    }

    @Test
    public void obstacleTraceAddsClosedPolygonToPlayArea() {
        CartographySession session = loadedSession(largeSquareArea());
        List<LatLon> obstacle = Arrays.asList(
                new LatLon(0.004, 0.004),
                new LatLon(0.004, 0.006),
                new LatLon(0.006, 0.006),
                new LatLon(0.006, 0.004));

        session.startObstacle();
        for (LatLon point : obstacle) {
            assertTrue(session.addObstaclePoint(point));
        }
        assertEquals(CartographySession.ObstacleCommitResult.COMPLETED,
                session.finishObstacle());

        assertEquals(1, session.getObstacles().size());
        PlayArea area = session.buildPlayArea().orElseThrow(AssertionError::new);
        assertFalse(area.contains(new LatLon(0.005, 0.005)));
        assertTrue(area.contains(new LatLon(0.002, 0.002)));
    }

    @Test
    public void obstacleTraceRejectsInvalidTopology() {
        CartographySession session = loadedSession(squareArea());
        List<LatLon> outside = Arrays.asList(
                new LatLon(0.002, 0.002),
                new LatLon(0.002, 0.003),
                new LatLon(0.003, 0.003),
                new LatLon(0.003, 0.002));

        session.startObstacle();
        for (LatLon point : outside) {
            session.addObstaclePoint(point);
        }

        assertEquals(CartographySession.ObstacleCommitResult.INVALID_TOPOLOGY,
                session.finishObstacle());
        assertTrue(session.getObstacles().isEmpty());
    }

    @Test
    public void obstacleTraceRejectsTooFewPoints() {
        CartographySession session = loadedSession(squareArea());
        session.startObstacle();
        session.addObstaclePoint(new LatLon(0.0002, 0.0002));
        session.addObstaclePoint(new LatLon(0.0002, 0.0004));

        assertEquals(CartographySession.ObstacleCommitResult.MIN_VERTICES,
                session.finishObstacle());
        assertTrue(session.getObstacles().isEmpty());
    }

    @Test
    public void obstacleTraceRequiresPolygonAndSupportsUndo() {
        CartographySession session = new CartographySession(CONFIG);
        assertThrows(IllegalStateException.class, session::startObstacle);

        CartographySession loaded = loadedSession(squareArea());
        loaded.startObstacle();
        loaded.addObstaclePoint(new LatLon(0.0002, 0.0002));
        loaded.addObstaclePoint(new LatLon(0.0002, 0.0004));
        assertTrue(loaded.undoObstaclePoint());
        assertEquals(1, loaded.getObstacleDraft().size());
        loaded.cancelObstacle();
        assertFalse(loaded.isTracingObstacle());
        assertTrue(loaded.getObstacleDraft().isEmpty());
    }

    @Test
    public void buildsPlayAreaFromEditedPolygonAndObstacles() {
        CartographySession session = loadedSession(squareArea());

        Optional<PlayArea> area = session.buildPlayArea();

        assertTrue(area.isPresent());
        assertEquals(session.getPolygon().getVertices(),
                area.get().getOuterPolygon().getVertices());
        assertTrue(new CartographySession(CONFIG).buildPlayArea().isEmpty());
    }

    @Test
    public void loadRestoresPolygonAndObstacles() {
        CartographySave save = CartographySave.of(largeSquareArea(),
                Collections.emptyList());
        CartographySession session = new CartographySession(CONFIG);

        session.load(save);

        assertTrue(session.hasPolygon());
        assertEquals(largeSquareArea().getOuterPolygon().getVertices(),
                session.getPolygon().getVertices());
        assertTrue(session.getObstacles().isEmpty());
    }

    @Test
    public void toSaveCapturesEditedArea() {
        CartographySession session = loadedSession(squareArea());

        CartographySave save = session.toSave(Collections.emptyList());

        assertEquals(squareVertices(), save.getOuter());
        assertTrue(save.getObstacles().isEmpty());
    }

    private static CartographySession loadedSession(PlayArea area) {
        CartographySession session = new CartographySession(CONFIG);
        session.load(CartographySave.of(area, Collections.emptyList()));
        return session;
    }

    private static GpsSample gps(LatLon position, long timestampMs) {
        return new GpsSample(position, 5.0, timestampMs * NANOS_PER_MS);
    }

    private static PlayArea squareArea() {
        return area(squareVertices());
    }

    private static PlayArea largeSquareArea() {
        return area(Arrays.asList(
                new LatLon(0.0, 0.0),
                new LatLon(0.0, 0.01),
                new LatLon(0.01, 0.01),
                new LatLon(0.01, 0.0)));
    }

    private static PlayArea area(List<LatLon> vertices) {
        GeoPolygon polygon = new GeoPolygon(vertices, 3, 0.5, EARTH_RADIUS_M);
        return new PlayArea(polygon, Collections.emptyList(), EARTH_RADIUS_M);
    }

    private static List<LatLon> squareVertices() {
        return Arrays.asList(
                new LatLon(0.0, 0.0),
                new LatLon(0.0, 0.001),
                new LatLon(0.001, 0.001),
                new LatLon(0.001, 0.0));
    }

    private static List<LatLon> squareWithEdgeMidpoints() {
        return Arrays.asList(
                new LatLon(0.0, 0.0),
                new LatLon(0.0, 0.0005),
                new LatLon(0.0, 0.001),
                new LatLon(0.0005, 0.001),
                new LatLon(0.001, 0.001),
                new LatLon(0.001, 0.0005),
                new LatLon(0.001, 0.0),
                new LatLon(0.0005, 0.0));
    }
}
