package com.example.ghostradar.domain.cartography;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class DouglasPeuckerSimplifierTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final LatLon ORIGIN = new LatLon(0.0, 0.0);

    @Test
    public void returnsEmptyAndSmallListsUnchanged() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());

        assertTrue(simplifier.simplify(Collections.emptyList()).isEmpty());
        assertEquals(Collections.singletonList(ORIGIN),
                simplifier.simplify(Collections.singletonList(ORIGIN)));

        List<LatLon> pair = Arrays.asList(ORIGIN, north(10.0));
        assertEquals(pair, simplifier.simplify(pair));
    }

    @Test
    public void removesCollinearIntermediatePoints() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());

        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, north(10.0), north(20.0), north(30.0)));

        assertEquals(Arrays.asList(ORIGIN, north(30.0)), simplified);
    }

    @Test
    public void keepsPointDeviatingMoreThanTolerance() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());
        LatLon deviation = east(north(10.0), 2.0);

        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, deviation, north(20.0)));

        assertEquals(Arrays.asList(ORIGIN, deviation, north(20.0)), simplified);
    }

    @Test
    public void dropsPointDeviatingLessThanTolerance() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());
        LatLon deviation = east(north(10.0), 0.5);

        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, deviation, north(20.0)));

        assertEquals(Arrays.asList(ORIGIN, north(20.0)), simplified);
    }

    @Test
    public void usesConfiguredTolerance() {
        GameConfig config = new GameConfig.Builder()
                .setDouglasPeuckerToleranceM(5.0)
                .build();
        DouglasPeuckerSimplifier simplifier = new DouglasPeuckerSimplifier(config);
        LatLon smallDeviation = east(north(10.0), 2.0);
        LatLon largeDeviation = east(north(10.0), 6.0);

        assertEquals(Arrays.asList(ORIGIN, north(20.0)),
                simplifier.simplify(Arrays.asList(ORIGIN, smallDeviation, north(20.0))));
        assertEquals(Arrays.asList(ORIGIN, largeDeviation, north(20.0)),
                simplifier.simplify(Arrays.asList(ORIGIN, largeDeviation, north(20.0))));
    }

    @Test
    public void keepsBothDeviationsAcrossRecursiveSegments() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());
        LatLon firstBump = east(north(10.0), 2.0);
        LatLon secondBump = west(north(20.0), 2.0);
        LatLon end = north(30.0);

        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, firstBump, secondBump, end));

        assertEquals(Arrays.asList(ORIGIN, firstBump, secondBump, end), simplified);
    }

    @Test
    public void preservesFirstAndLastEvenWhenTheyCoincide() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());

        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, north(10.0), east(north(10.0), 10.0), ORIGIN));

        assertEquals(ORIGIN, simplified.get(0));
        assertEquals(ORIGIN, simplified.get(simplified.size() - 1));
        assertTrue(simplified.size() >= 2);
    }

    @Test
    public void resultIsUnmodifiableAndOrdered() {
        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());
        List<LatLon> simplified = simplifier.simplify(Arrays.asList(
                ORIGIN, north(10.0), north(20.0)));

        assertThrows(UnsupportedOperationException.class, () -> simplified.add(ORIGIN));
        assertTrue(simplified.indexOf(ORIGIN) < simplified.indexOf(north(20.0)));
    }

    @Test
    public void rejectsNullDependenciesAndInvalidInput() {
        assertThrows(IllegalArgumentException.class,
                () -> new DouglasPeuckerSimplifier(null));

        DouglasPeuckerSimplifier simplifier =
                new DouglasPeuckerSimplifier(GameConfig.defaults());
        assertThrows(IllegalArgumentException.class, () -> simplifier.simplify(null));
        assertThrows(IllegalArgumentException.class,
                () -> simplifier.simplify(Arrays.asList(ORIGIN, null, north(10.0))));
    }

    private static LatLon north(double distanceM) {
        return GeoMath.destination(ORIGIN, 0.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon east(LatLon from, double distanceM) {
        return GeoMath.destination(from, 90.0, distanceM, EARTH_RADIUS_M);
    }

    private static LatLon west(LatLon from, double distanceM) {
        return GeoMath.destination(from, 270.0, distanceM, EARTH_RADIUS_M);
    }
}
