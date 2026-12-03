package com.example.ghostradar.ui;

import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.LatLon;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class RadarGeometryTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final double RANGE_M = 100.0;
    private static final LatLon PLAYER = new LatLon(0.0, 0.0);

    @Test
    public void northTargetIsStraightUpWhenFacingNorth() {
        LatLon ghost = GeoMath.destination(PLAYER, 0.0, 30.0, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 0.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(30.0, contact.getDistanceM(), 0.01);
        assertEquals(0.0, contact.getRelativeBearingDeg(), 0.01);
        assertEquals(0.0, contact.getNormalizedX(), 0.001);
        assertEquals(0.30, contact.getNormalizedY(), 0.001);
        assertTrue(contact.isInRange());
    }

    @Test
    public void eastTargetIsRightWhenFacingNorth() {
        LatLon ghost = GeoMath.destination(PLAYER, 90.0, 30.0, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 0.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(90.0, contact.getRelativeBearingDeg(), 0.01);
        assertEquals(0.30, contact.getNormalizedX(), 0.001);
        assertEquals(0.0, contact.getNormalizedY(), 0.001);
    }

    @Test
    public void phoneHeadingRotatesTargetAroundThePlayer() {
        LatLon ghost = GeoMath.destination(PLAYER, 0.0, 30.0, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 90.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(270.0, contact.getRelativeBearingDeg(), 0.01);
        assertEquals(-0.30, contact.getNormalizedX(), 0.001);
        assertEquals(0.0, contact.getNormalizedY(), 0.001);
    }

    @Test
    public void relativeBearingWrapsAroundNorth() {
        LatLon ghost = GeoMath.destination(PLAYER, 10.0, 30.0, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 350.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(20.0, contact.getRelativeBearingDeg(), 0.01);
    }

    @Test
    public void targetOutsideRangeIsMarkedOutOfRange() {
        LatLon ghost = GeoMath.destination(PLAYER, 0.0, 150.0, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 0.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(150.0, contact.getDistanceM(), 0.01);
        assertFalse(contact.isInRange());
        assertEquals(1.5, contact.getNormalizedY(), 0.001);
    }

    @Test
    public void rangeBoundaryIsInclusive() {
        LatLon ghost = GeoMath.destination(PLAYER, 0.0, RANGE_M, EARTH_RADIUS_M);

        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, ghost, 0.0, RANGE_M, EARTH_RADIUS_M);

        assertTrue(contact.isInRange());
    }

    @Test
    public void samePositionProducesZeroDistance() {
        RadarGeometry.RadarContact contact = RadarGeometry.compute(
                PLAYER, PLAYER, 42.0, RANGE_M, EARTH_RADIUS_M);

        assertEquals(0.0, contact.getDistanceM(), 0.0);
        assertEquals(0.0, contact.getNormalizedX(), 0.0);
        assertEquals(0.0, contact.getNormalizedY(), 0.0);
        assertTrue(contact.isInRange());
    }

    @Test
    public void rejectsNullAndInvalidArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(null, PLAYER, 0.0, RANGE_M, EARTH_RADIUS_M));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, null, 0.0, RANGE_M, EARTH_RADIUS_M));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, PLAYER, Double.NaN, RANGE_M, EARTH_RADIUS_M));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, PLAYER, 0.0, 0.0, EARTH_RADIUS_M));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, PLAYER, 0.0, Double.NaN, EARTH_RADIUS_M));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, PLAYER, 0.0, RANGE_M, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> RadarGeometry.compute(PLAYER, PLAYER, 0.0, RANGE_M, Double.NaN));
    }
}
