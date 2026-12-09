package com.example.ghostradar.ui;

import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.MapProjection;
import com.example.ghostradar.domain.geo.PlayArea;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class MapTransformTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final double METERS_PER_DEGREE = EARTH_RADIUS_M * Math.PI / 180.0;
    private static final float VIEW_SIZE_PX = 400f;
    private static final float PADDING_PX = 20f;

    @Test
    public void fitsRectangleAndCentersIt() {
        PlayArea area = rectangle(200.0, 100.0);
        MapTransform transform = MapTransform.fit(new MapProjection(area), area,
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        assertEquals(1.8f, transform.getScalePxPerM(), 0.0001f);
        assertEquals(20.0f, transform.toScreenX(-100.0), 0.0001f);
        assertEquals(380.0f, transform.toScreenX(100.0), 0.0001f);
        assertEquals(290.0f, transform.toScreenY(-50.0), 0.0001f);
        assertEquals(110.0f, transform.toScreenY(50.0), 0.0001f);
    }

    @Test
    public void northIsUpAndSouthIsDown() {
        PlayArea area = rectangle(200.0, 100.0);
        MapTransform transform = MapTransform.fit(new MapProjection(area), area,
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        assertTrue(transform.toScreenY(50.0) < transform.toScreenY(-50.0));
    }

    @Test
    public void projectedVerticesStayInsidePadding() {
        PlayArea area = rectangle(200.0, 100.0);
        MapProjection projection = new MapProjection(area);
        MapTransform transform = MapTransform.fit(projection, area,
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        for (LatLon vertex : area.getOuterPolygon().getVertices()) {
            MapProjection.MapPoint point = projection.project(vertex);
            float x = transform.toScreenX(point.getXM());
            float y = transform.toScreenY(point.getYM());
            assertTrue(x >= PADDING_PX - 0.001f && x <= VIEW_SIZE_PX - PADDING_PX + 0.001f);
            assertTrue(y >= PADDING_PX - 0.001f && y <= VIEW_SIZE_PX - PADDING_PX + 0.001f);
        }
    }

    @Test
    public void radiusScalesWithMap() {
        PlayArea area = rectangle(200.0, 100.0);
        MapTransform transform = MapTransform.fit(new MapProjection(area), area,
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        assertEquals(18.0f, transform.toScreenRadius(10.0), 0.0001f);
    }

    @Test
    public void screenCoordinatesConvertBackToEnu() {
        PlayArea area = rectangle(200.0, 100.0);
        MapTransform transform = MapTransform.fit(new MapProjection(area), area,
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        assertEquals(-100.0, transform.fromScreenX(20.0f), 0.0001);
        assertEquals(100.0, transform.fromScreenX(380.0f), 0.0001);
        assertEquals(-50.0, transform.fromScreenY(290.0f), 0.0001);
        assertEquals(50.0, transform.fromScreenY(110.0f), 0.0001);
        assertThrows(IllegalArgumentException.class,
                () -> transform.fromScreenX(Float.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> transform.fromScreenY(Float.POSITIVE_INFINITY));
    }

    @Test
    public void fitsPreviewPointsIncludingSinglePoint() {
        LatLon center = new LatLon(0.0, 0.0);
        MapProjection projection = new MapProjection(
                Collections.singletonList(center), EARTH_RADIUS_M);
        MapTransform transform = MapTransform.fit(projection,
                Collections.singletonList(center),
                VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX);

        MapProjection.MapPoint point = projection.project(center);
        assertEquals(VIEW_SIZE_PX / 2f, transform.toScreenX(point.getXM()), 0.0001f);
        assertEquals(VIEW_SIZE_PX / 2f, transform.toScreenY(point.getYM()), 0.0001f);
    }

    @Test
    public void rejectsNullAndInvalidViewport() {
        PlayArea area = rectangle(200.0, 100.0);
        MapProjection projection = new MapProjection(area);

        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(null, area, VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX));
        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(projection, null, VIEW_SIZE_PX, VIEW_SIZE_PX, PADDING_PX));
        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(projection, area, 0f, VIEW_SIZE_PX, PADDING_PX));
        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(projection, area, VIEW_SIZE_PX, -1f, PADDING_PX));
        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(projection, area, VIEW_SIZE_PX, VIEW_SIZE_PX, -1f));
        assertThrows(IllegalArgumentException.class,
                () -> MapTransform.fit(projection, area, 100f, 100f, 50f));
    }

    private static PlayArea rectangle(double widthM, double heightM) {
        double halfLatitude = (heightM / 2.0) / METERS_PER_DEGREE;
        double halfLongitude = (widthM / 2.0) / METERS_PER_DEGREE;
        GeoPolygon outer = new GeoPolygon(Arrays.asList(
                new LatLon(-halfLatitude, -halfLongitude),
                new LatLon(-halfLatitude, halfLongitude),
                new LatLon(halfLatitude, halfLongitude),
                new LatLon(halfLatitude, -halfLongitude)),
                3, 0.5, EARTH_RADIUS_M);
        return new PlayArea(outer, Collections.emptyList(), EARTH_RADIUS_M);
    }
}
