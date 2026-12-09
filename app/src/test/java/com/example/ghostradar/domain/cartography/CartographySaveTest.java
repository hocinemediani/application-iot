package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.HauntedZone;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.PlayArea;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CartographySaveTest {

    private static final GameConfig CONFIG = GameConfig.defaults();
    private static final double EARTH_RADIUS_M = CONFIG.getEarthRadiusM();
    private static final List<LatLon> OUTER = Arrays.asList(
            new LatLon(0.0, 0.0),
            new LatLon(0.0, 0.01),
            new LatLon(0.01, 0.01),
            new LatLon(0.01, 0.0));
    private static final List<LatLon> OBSTACLE = Arrays.asList(
            new LatLon(0.004, 0.004),
            new LatLon(0.004, 0.006),
            new LatLon(0.006, 0.006),
            new LatLon(0.006, 0.004));

    @Test
    public void roundTripsThroughGson() {
        PlayArea area = area(OUTER, Collections.singletonList(OBSTACLE));
        List<HauntedZone> zones = Arrays.asList(
                HauntedZone.circle(new LatLon(0.002, 0.002), 25.0, EARTH_RADIUS_M),
                HauntedZone.polygon(new GeoPolygon(OBSTACLE, 3, 0.5, EARTH_RADIUS_M)));

        CartographySave save = CartographySave.of(area, zones);
        Gson gson = new Gson();
        CartographySave restored = gson.fromJson(gson.toJson(save), CartographySave.class);

        PlayArea restoredArea = restored.toPlayArea(CONFIG);
        assertEquals(OUTER, restoredArea.getOuterPolygon().getVertices());
        assertEquals(1, restoredArea.getObstacles().size());
        assertEquals(OBSTACLE, restoredArea.getObstacles().get(0).getVertices());

        List<HauntedZone> restoredZones = restored.toHauntedZones(CONFIG);
        assertEquals(2, restoredZones.size());
        assertTrue(restoredZones.get(0).isCircle());
        assertEquals(new LatLon(0.002, 0.002), restoredZones.get(0).getCenter());
        assertEquals(25.0, restoredZones.get(0).getRadiusM(), 0.0);
        assertFalse(restoredZones.get(1).isCircle());
        assertEquals(OBSTACLE, restoredZones.get(1).getPolygon().getVertices());
    }

    @Test
    public void exposesDefensiveCopies() {
        PlayArea area = area(OUTER, Collections.singletonList(OBSTACLE));
        CartographySave save = CartographySave.of(area, Collections.emptyList());

        assertThrows(UnsupportedOperationException.class,
                () -> save.getOuter().add(new LatLon(0.0, 0.0)));
        assertThrows(UnsupportedOperationException.class,
                () -> save.getObstacles().add(Collections.emptyList()));
    }

    @Test
    public void toPlayAreaRejectsInvalidSavedGeometry() {
        CartographySave tooFewVertices = CartographySave.ofPoints(
                Arrays.asList(OUTER.get(0), OUTER.get(1)),
                Collections.emptyList(),
                Collections.emptyList());

        assertThrows(IllegalArgumentException.class,
                () -> tooFewVertices.toPlayArea(CONFIG));
    }

    @Test
    public void toHauntedZonesRejectsMalformedCircle() {
        CartographySave save = CartographySave.ofCircleZone(
                new LatLon(0.0, 0.0), -1.0);

        assertThrows(IllegalArgumentException.class,
                () -> save.toHauntedZones(CONFIG));
    }

    @Test
    public void rejectsNullInputs() {
        PlayArea area = area(OUTER, Collections.emptyList());

        assertThrows(IllegalArgumentException.class, () -> CartographySave.of(null,
                Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> CartographySave.of(area, null));
        assertThrows(IllegalArgumentException.class, () -> CartographySave.of(area,
                Arrays.asList((HauntedZone) null)));
    }

    private static PlayArea area(List<LatLon> outer, List<List<LatLon>> obstacles) {
        GeoPolygon outerPolygon = new GeoPolygon(outer, 3, 0.5, EARTH_RADIUS_M);
        List<GeoPolygon> polygons = new java.util.ArrayList<>();
        for (List<LatLon> obstacle : obstacles) {
            polygons.add(new GeoPolygon(obstacle, 3, 0.5, EARTH_RADIUS_M));
        }
        return new PlayArea(outerPolygon, polygons, EARTH_RADIUS_M);
    }
}
