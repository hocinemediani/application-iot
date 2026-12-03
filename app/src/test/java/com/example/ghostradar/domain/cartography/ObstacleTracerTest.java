package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ObstacleTracerTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final LatLon ORIGIN = new LatLon(0.0, 0.0);

    @Test
    public void addsPointsAndExposesImmutableCopy() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());

        assertEquals(0, tracer.getPointCount());
        assertTrue(tracer.addPoint(ORIGIN));
        assertTrue(tracer.addPoint(north(10.0)));

        List<LatLon> points = tracer.getPoints();
        assertEquals(Arrays.asList(ORIGIN, north(10.0)), points);
        assertThrows(UnsupportedOperationException.class, () -> points.add(north(20.0)));
        assertFalse(tracer.isClosed());
        assertFalse(tracer.getPolygon().isPresent());
    }

    @Test
    public void rejectsPointTooCloseToAnyExistingPoint() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));

        assertFalse(tracer.addPoint(east(ORIGIN, 0.2)));
        assertFalse(tracer.addPoint(east(north(10.0), 0.2)));
        assertEquals(2, tracer.getPointCount());
    }

    @Test
    public void undoRemovesLastPointAndStopsAtEmpty() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));
        tracer.addPoint(east(ORIGIN, 10.0));

        assertTrue(tracer.undoLastPoint());
        assertEquals(Arrays.asList(ORIGIN, north(10.0)), tracer.getPoints());
        assertTrue(tracer.undoLastPoint());
        assertEquals(Arrays.asList(ORIGIN), tracer.getPoints());
        assertTrue(tracer.undoLastPoint());
        assertTrue(tracer.getPoints().isEmpty());
        assertFalse(tracer.undoLastPoint());
    }

    @Test
    public void undoDisabledDoesNothing() {
        GameConfig config = new GameConfig.Builder()
                .setCartographyUndoEnabled(false)
                .build();
        ObstacleTracer tracer = new ObstacleTracer(config);
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));

        assertFalse(tracer.undoLastPoint());
        assertEquals(2, tracer.getPointCount());
    }

    @Test
    public void closeBuildsValidatedPolygon() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        List<LatLon> points = squarePoints();
        for (LatLon point : points) {
            assertTrue(tracer.addPoint(point));
        }

        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());
        assertTrue(tracer.isClosed());
        assertTrue(tracer.getPolygon().isPresent());
        assertEquals(points, tracer.getPolygon().get().getVertices());
        assertEquals(EARTH_RADIUS_M, tracer.getPolygon().get().getEarthRadiusM(), 0.0);
        assertTrue(tracer.getPolygon().get().contains(east(north(5.0), 5.0)));
    }

    @Test
    public void closeRejectsTooFewPointsAndCanRecover() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));

        assertEquals(ObstacleTraceResult.MIN_VERTICES, tracer.close());
        assertFalse(tracer.isClosed());
        assertFalse(tracer.getPolygon().isPresent());
        assertEquals(2, tracer.getPointCount());

        assertTrue(tracer.addPoint(east(ORIGIN, 10.0)));
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());
    }

    @Test
    public void closeRejectsSelfIntersection() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        for (LatLon point : bowtiePoints()) {
            assertTrue(tracer.addPoint(point));
        }

        assertEquals(ObstacleTraceResult.SELF_INTERSECTION, tracer.close());
        assertFalse(tracer.isClosed());
        assertEquals(4, tracer.getPointCount());
    }

    @Test
    public void closeRejectsDegeneratePolygon() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));
        tracer.addPoint(north(20.0));

        assertEquals(ObstacleTraceResult.DEGENERATE, tracer.close());
        assertFalse(tracer.isClosed());
    }

    @Test
    public void failedCloseKeepsTraceEditable() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        for (LatLon point : bowtiePoints()) {
            tracer.addPoint(point);
        }

        assertEquals(ObstacleTraceResult.SELF_INTERSECTION, tracer.close());
        assertTrue(tracer.undoLastPoint());
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());
    }

    @Test
    public void resetClearsTraceAfterClose() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        for (LatLon point : squarePoints()) {
            tracer.addPoint(point);
        }
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());

        tracer.reset();

        assertFalse(tracer.isClosed());
        assertEquals(0, tracer.getPointCount());
        assertFalse(tracer.getPolygon().isPresent());
        assertTrue(tracer.addPoint(ORIGIN));
    }

    @Test
    public void cannotAddPointAfterCloseButCloseIsIdempotent() {
        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        for (LatLon point : squarePoints()) {
            tracer.addPoint(point);
        }
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());

        assertThrows(IllegalStateException.class, () -> tracer.addPoint(north(30.0)));
        assertFalse(tracer.undoLastPoint());
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());
    }

    @Test
    public void usesConfiguredMinimumVertices() {
        GameConfig config = new GameConfig.Builder()
                .setMinPolygonVertices(4)
                .build();
        ObstacleTracer tracer = new ObstacleTracer(config);
        tracer.addPoint(ORIGIN);
        tracer.addPoint(north(10.0));
        tracer.addPoint(east(north(10.0), 10.0));

        assertEquals(ObstacleTraceResult.MIN_VERTICES, tracer.close());

        tracer.addPoint(east(ORIGIN, 10.0));
        assertEquals(ObstacleTraceResult.COMPLETED, tracer.close());
    }

    @Test
    public void usesConfiguredMinimumVertexDistance() {
        GameConfig config = new GameConfig.Builder()
                .setMinVertexDistanceM(5.0)
                .build();
        ObstacleTracer tracer = new ObstacleTracer(config);
        tracer.addPoint(ORIGIN);

        assertFalse(tracer.addPoint(east(ORIGIN, 4.0)));
        assertTrue(tracer.addPoint(east(ORIGIN, 6.0)));
    }

    @Test
    public void rejectsNullArguments() {
        assertThrows(IllegalArgumentException.class, () -> new ObstacleTracer(null));

        ObstacleTracer tracer = new ObstacleTracer(GameConfig.defaults());
        assertThrows(IllegalArgumentException.class, () -> tracer.addPoint(null));
    }

    private static List<LatLon> squarePoints() {
        LatLon a = ORIGIN;
        LatLon b = north(10.0);
        LatLon c = east(b, 10.0);
        LatLon d = east(a, 10.0);
        return Arrays.asList(a, b, c, d);
    }

    private static List<LatLon> bowtiePoints() {
        return Arrays.asList(ORIGIN, east(north(10.0), 10.0),
                east(ORIGIN, 10.0), north(10.0));
    }

    private static LatLon north(double distanceM) {
        return GeoMath.destination(ORIGIN, 0.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon east(LatLon from, double distanceM) {
        return GeoMath.destination(from, 90.0, distanceM, EARTH_RADIUS_M);
    }
}
