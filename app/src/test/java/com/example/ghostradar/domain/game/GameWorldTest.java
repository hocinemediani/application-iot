package com.example.ghostradar.domain.game;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.entity.Ghost;
import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.HauntedZone;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.PlayArea;
import com.example.ghostradar.domain.sensors.GpsSample;
import com.example.ghostradar.domain.sensors.SensorFrame;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GameWorldTest {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final double MIN_VERTEX_DISTANCE_M = 0.5;
    private static final int SPAWN_ATTEMPTS = 10;
    private static final LatLon PLAYER = new LatLon(0.0, 0.0);

    @Test
    public void rejectsNullDependenciesAndInvalidZones() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        PlayArea area = playArea();
        List<HauntedZone> zones = Collections.singletonList(zone());

        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(null, session, area, zones, random,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, null, area, zones, random,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, null, zones, random,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area, null, random,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area,
                        Collections.<HauntedZone>singletonList(null), random,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area, zones, null,
                        () -> false, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area, zones, random,
                        null, SPAWN_ATTEMPTS));
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area, zones, random,
                        () -> false, 0));

        HauntedZone divergent = HauntedZone.circle(PLAYER, 100.0, 6_400_000.0);
        assertThrows(IllegalArgumentException.class,
                () -> new GameWorld(config, session, area,
                        Collections.singletonList(divergent), random,
                        () -> false, SPAWN_ATTEMPTS));
    }

    @Test
    public void rejectsNullFrame() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertThrows(IllegalArgumentException.class, () -> world.onFrame(null));
    }

    @Test
    public void spawnsGhostInsideZoneAndStartsTracking() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        world.onFrame(frameAt(PLAYER));

        assertEquals(GameState.TRACKING, session.getState());
        Optional<Ghost> ghost = world.getGhost();
        assertTrue(ghost.isPresent());
        assertEquals(15.0, distance(PLAYER, ghost.get().getPosition()), 0.05);
        assertTrue(zone().contains(ghost.get().getPosition()));
        assertTrue(playArea().contains(ghost.get().getPosition()));
    }

    @Test
    public void doesNotSpawnOutsideZone() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        HauntedZone farZone = HauntedZone.circle(
                new LatLon(0.005, 0.005), 50.0, EARTH_RADIUS_M);
        GameWorld world = new GameWorld(config, session, playArea(),
                Collections.singletonList(farZone), random, () -> false, SPAWN_ATTEMPTS);

        world.onFrame(frameAt(PLAYER));

        assertFalse(world.getGhost().isPresent());
        assertEquals(GameState.EXPLORATION, session.getState());
    }

    @Test
    public void doesNotSpawnDuringCooldown() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);

        session.startTracking();
        session.onGhostInCaptureRange();
        clock.advanceMs(1_000L);
        session.update();
        clock.advanceMs(2_000L);
        session.update();
        assertTrue(session.completeCapture());
        assertTrue(session.acknowledgeReward());
        assertTrue(session.getCooldownRemainingMs() > 0L);

        GameWorld world = newWorld(config, session, random, () -> false);
        world.onFrame(frameAt(PLAYER));

        assertFalse(world.getGhost().isPresent());
        assertEquals(GameState.EXPLORATION, session.getState());
    }

    @Test
    public void ghostFleesAwayFromPlayer() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        world.onFrame(frameAt(PLAYER));
        Ghost ghost = world.getGhost().get();
        double before = distance(PLAYER, ghost.getPosition());

        world.onFrame(frameAt(PLAYER));
        double after = distance(PLAYER, ghost.getPosition());

        assertEquals(0.12, after - before, 0.01);
    }

    @Test
    public void noiseAlertDoublesFleeStep() {
        GameConfig config = GameConfig.defaults();
        GameWorld quiet = newWorld(config,
                new GameSession(config, new FakeClock(), new FixedRandomSource(0.0)),
                new FixedRandomSource(0.0), () -> false);
        GameWorld noisy = newWorld(config,
                new GameSession(config, new FakeClock(), new FixedRandomSource(0.0)),
                new FixedRandomSource(0.0), () -> true);

        quiet.onFrame(frameAt(PLAYER));
        noisy.onFrame(frameAt(PLAYER));
        double quietBefore = distance(PLAYER, quiet.getGhost().get().getPosition());
        double noisyBefore = distance(PLAYER, noisy.getGhost().get().getPosition());

        quiet.onFrame(frameAt(PLAYER));
        noisy.onFrame(frameAt(PLAYER));
        double quietStep = distance(PLAYER, quiet.getGhost().get().getPosition()) - quietBefore;
        double noisyStep = distance(PLAYER, noisy.getGhost().get().getPosition()) - noisyBefore;

        assertEquals(0.12, quietStep, 0.01);
        assertEquals(0.24, noisyStep, 0.01);
    }

    @Test
    public void captureRangeTriggersCaptureWhenScreamerDisabled() {
        GameConfig config = new GameConfig.Builder().setScreamerEnabled(false).build();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        world.onFrame(frameAt(PLAYER));
        LatLon nearGhost = GeoMath.destination(PLAYER, 0.0, 14.0, EARTH_RADIUS_M);
        world.onFrame(frameAt(nearGhost));

        assertEquals(GameState.CAPTURE, session.getState());
        assertTrue(world.getGhost().isPresent());
    }

    @Test
    public void ghostStaysFrozenDuringScreamerAndCapture() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        world.onFrame(frameAt(PLAYER));
        LatLon nearGhost = GeoMath.destination(PLAYER, 0.0, 14.0, EARTH_RADIUS_M);
        world.onFrame(frameAt(nearGhost));
        assertEquals(GameState.TRACKING, session.getState());
        LatLon frozen = world.getGhost().get().getPosition();

        clock.advanceMs(1_000L);
        world.onFrame(frameAt(nearGhost));
        assertEquals(GameState.SCREAMER, session.getState());
        assertEquals(frozen, world.getGhost().get().getPosition());

        clock.advanceMs(2_000L);
        world.onFrame(frameAt(nearGhost));
        assertEquals(GameState.CAPTURE, session.getState());
        assertEquals(frozen, world.getGhost().get().getPosition());
    }

    @Test
    public void playerLeavingAreaPausesAndReentryResumes() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        world.onFrame(frameAt(PLAYER));
        Ghost ghost = world.getGhost().get();
        LatLon frozen = ghost.getPosition();

        world.onFrame(frameAt(new LatLon(0.02, 0.02)));
        assertTrue(session.isPaused());
        assertEquals(frozen, ghost.getPosition());

        world.onFrame(frameAt(PLAYER));
        assertFalse(session.isPaused());
    }

    @Test
    public void completeCaptureClearsGhostAndRewards() {
        GameConfig config = new GameConfig.Builder().setScreamerEnabled(false).build();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        triggerCapture(world);

        assertTrue(world.completeCapture());
        assertEquals(GameState.RECOMPENSE, session.getState());
        assertFalse(world.getGhost().isPresent());

        assertTrue(world.acknowledgeReward());
        assertEquals(GameState.EXPLORATION, session.getState());
    }

    @Test
    public void failCaptureClearsGhostAndReturnsToExploration() {
        GameConfig config = new GameConfig.Builder().setScreamerEnabled(false).build();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        triggerCapture(world);

        assertTrue(world.failCapture());
        assertEquals(GameState.EXPLORATION, session.getState());
        assertFalse(world.getGhost().isPresent());
    }

    @Test
    public void captureTransitionsRejectedOutsideCapture() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        assertFalse(world.completeCapture());
        assertFalse(world.failCapture());
        assertFalse(world.acknowledgeReward());
        assertEquals(GameState.EXPLORATION, session.getState());
    }

    @Test
    public void noGpsFrameStillAdvancesSession() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = new GameWorld(config, session, playArea(),
                Collections.emptyList(), random, () -> false, SPAWN_ATTEMPTS);

        session.startTracking();
        session.onGhostInCaptureRange();
        clock.advanceMs(1_000L);
        world.onFrame(SensorFrame.EMPTY);

        assertEquals(GameState.SCREAMER, session.getState());
        assertFalse(world.getGhost().isPresent());
    }

    @Test
    public void placesAdminZoneWithConfiguredDefaultRadiusAtFront() {
        GameConfig config = new GameConfig.Builder()
                .setAdminZoneDefaultRadiusM(12.0)
                .build();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        HauntedZone existing = zone();
        GameWorld world = new GameWorld(config, new GameSession(config, clock, random),
                playArea(), Collections.singletonList(existing), random,
                () -> false, SPAWN_ATTEMPTS);

        HauntedZone placed = world.placeAdminZone(new LatLon(0.001, 0.001));

        assertTrue(placed.isCircle());
        assertEquals(new LatLon(0.001, 0.001), placed.getCenter());
        assertEquals(12.0, placed.getRadiusM(), 0.0);
        assertEquals(EARTH_RADIUS_M, placed.getEarthRadiusM(), 0.0);
        assertEquals(2, world.getZones().size());
        assertSame(placed, world.getZones().get(0));
        assertSame(existing, world.getZones().get(1));
    }

    @Test
    public void placesAdminZoneWithCustomRadius() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        HauntedZone placed = world.placeAdminZone(PLAYER, 42.0);

        assertEquals(PLAYER, placed.getCenter());
        assertEquals(42.0, placed.getRadiusM(), 0.0);
        assertTrue(placed.contains(
                GeoMath.destination(PLAYER, 0.0, 41.0, EARTH_RADIUS_M)));
        assertFalse(placed.contains(
                GeoMath.destination(PLAYER, 0.0, 43.0, EARTH_RADIUS_M)));
    }

    @Test
    public void placesAdminZoneOutsidePlayAreaWithoutGeographicConstraint() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        LatLon outside = new LatLon(1.0, 1.0);

        HauntedZone placed = world.placeAdminZone(outside, 25.0);

        assertEquals(outside, placed.getCenter());
        assertEquals(placed, world.getZones().get(0));
    }

    @Test
    public void repeatedAdminPlacementsInsertNewestFirst() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        HauntedZone existing = zone();
        GameWorld world = new GameWorld(config, new GameSession(config, clock, random),
                playArea(), Collections.singletonList(existing), random,
                () -> false, SPAWN_ATTEMPTS);
        LatLon firstCenter = new LatLon(0.001, 0.001);
        LatLon secondCenter = new LatLon(0.002, 0.002);

        HauntedZone first = world.placeAdminZone(firstCenter, 10.0);
        HauntedZone second = world.placeAdminZone(secondCenter, 20.0);

        assertEquals(3, world.getZones().size());
        assertSame(second, world.getZones().get(0));
        assertSame(first, world.getZones().get(1));
        assertSame(existing, world.getZones().get(2));
    }

    @Test
    public void placedAdminZoneTakesSpawnPriority() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        world.placeAdminZone(PLAYER, 10.0);

        world.onFrame(frameAt(PLAYER));

        assertEquals(GameState.TRACKING, session.getState());
        assertTrue(distance(PLAYER, world.getGhost().get().getPosition()) <= 10.0);
    }

    @Test
    public void newestAdminZoneTakesSpawnPriority() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        LatLon northCenter = GeoMath.destination(PLAYER, 0.0, 50.0, EARTH_RADIUS_M);
        LatLon southCenter = GeoMath.destination(PLAYER, 180.0, 50.0, EARTH_RADIUS_M);
        world.placeAdminZone(northCenter, 60.0);
        world.placeAdminZone(southCenter, 60.0);

        world.onFrame(frameAt(PLAYER));

        assertEquals(GameState.TRACKING, session.getState());
        assertTrue(world.getGhost().get().getPosition().getLatitude()
                < PLAYER.getLatitude());
    }

    @Test
    public void rejectsInvalidAdminPlacementWithoutChangingZones() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertThrows(IllegalArgumentException.class,
                () -> world.placeAdminZone(null));
        assertThrows(IllegalArgumentException.class,
                () -> world.placeAdminZone(PLAYER, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> world.placeAdminZone(PLAYER, -1.0));
        assertThrows(IllegalArgumentException.class,
                () -> world.placeAdminZone(PLAYER, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> world.placeAdminZone(PLAYER, Double.POSITIVE_INFINITY));

        assertEquals(1, world.getZones().size());
    }

    @Test
    public void zonesViewRemainsUnmodifiableAfterPlacement() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        List<HauntedZone> zones = world.getZones();

        world.placeAdminZone(PLAYER, 10.0);

        assertEquals(2, zones.size());
        assertThrows(UnsupportedOperationException.class,
                () -> zones.add(zone()));
    }

    @Test
    public void spawnAdminUsesExactMapPointWithoutZoneOrProbability() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource forbidden = new RandomSource() {
            @Override
            public double nextDouble() {
                throw new AssertionError("random must not be used by admin spawn");
            }

            @Override
            public int nextInt(int boundExclusive) {
                throw new AssertionError("random must not be used by admin spawn");
            }
        };
        GameSession session = new GameSession(config, clock, forbidden);
        GameWorld world = new GameWorld(config, session, playArea(),
                Collections.emptyList(), forbidden, () -> false, SPAWN_ATTEMPTS);
        LatLon mapPoint = new LatLon(0.005, 0.005);

        assertTrue(world.spawnAdmin(mapPoint));

        assertEquals(GameState.TRACKING, session.getState());
        assertTrue(world.getGhost().isPresent());
        assertEquals(mapPoint, world.getGhost().get().getPosition());
    }

    @Test
    public void spawnAdminRejectsInvalidMapPointWithoutStartingTracking() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);

        assertThrows(IllegalArgumentException.class, () -> world.spawnAdmin(null));
        assertThrows(IllegalArgumentException.class,
                () -> world.spawnAdmin(new LatLon(1.0, 1.0)));

        PlayArea areaWithObstacle = new PlayArea(
                square(-0.01, -0.01, 0.01, 0.01),
                Collections.singletonList(square(-0.001, -0.001, 0.001, 0.001)),
                EARTH_RADIUS_M);
        GameWorld obstacleWorld = new GameWorld(config,
                new GameSession(config, clock, random), areaWithObstacle,
                Collections.emptyList(), random, () -> false, SPAWN_ATTEMPTS);
        assertThrows(IllegalArgumentException.class,
                () -> obstacleWorld.spawnAdmin(PLAYER));

        assertEquals(GameState.EXPLORATION, session.getState());
        assertFalse(world.getGhost().isPresent());
        assertEquals(GameState.EXPLORATION,
                obstacleWorld.getSession().getState());
        assertFalse(obstacleWorld.getGhost().isPresent());
    }

    @Test
    public void spawnAdminRejectedDuringTrackingKeepsCurrentGhost() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        world.onFrame(frameAt(PLAYER));
        Ghost current = world.getGhost().get();

        assertFalse(world.spawnAdmin(new LatLon(0.005, 0.005)));

        assertEquals(GameState.TRACKING, session.getState());
        assertSame(current, world.getGhost().get());
    }

    @Test
    public void spawnAdminRejectedDuringCooldown() {
        GameConfig config = new GameConfig.Builder()
                .setScreamerEnabled(false)
                .build();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        triggerCapture(world);
        assertTrue(world.failCapture());
        assertTrue(session.getCooldownRemainingMs() > 0L);

        assertFalse(world.spawnAdmin(new LatLon(0.005, 0.005)));

        assertEquals(GameState.EXPLORATION, session.getState());
        assertFalse(world.getGhost().isPresent());
    }

    @Test
    public void spawnAdminRejectedWhilePaused() {
        GameConfig config = GameConfig.defaults();
        FakeClock clock = new FakeClock();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        session.setPlayerInsidePlayArea(false);
        assertTrue(session.isPaused());

        assertFalse(world.spawnAdmin(new LatLon(0.005, 0.005)));

        assertEquals(GameState.EXPLORATION, session.getState());
        assertFalse(world.getGhost().isPresent());
    }

    @Test
    public void placeMineRequiresPlayablePositionAndRejectsNull() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertThrows(IllegalArgumentException.class, () -> world.placeMine(null));
        assertFalse(world.placeMine(new LatLon(0.02, 0.02)));
        assertEquals(0, world.getActiveMineCount());

        assertTrue(world.placeMine(PLAYER));
        assertEquals(1, world.getActiveMineCount());
    }

    @Test
    public void placeMineEnforcesMinimumDistanceAndMaximum() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertTrue(world.placeMine(PLAYER));
        assertFalse(world.placeMine(destination(90.0, 4.9)));
        assertTrue(world.placeMine(destination(90.0, 5.1)));
        assertTrue(world.placeMine(destination(90.0, 12.0)));
        assertEquals(3, world.getActiveMineCount());
        assertFalse(world.placeMine(destination(90.0, 18.0)));
        assertEquals(3, world.getActiveMineCount());
    }

    @Test
    public void placeMineAllowedDuringTracking() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        world.onFrame(frameAt(PLAYER));
        assertEquals(GameState.TRACKING, world.getSession().getState());

        assertTrue(world.placeMine(PLAYER));
        assertEquals(1, world.getActiveMineCount());
    }

    @Test
    public void mineTriggersAndStunsGhostDuringTracking() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        LatLon minePosition = destination(0.0, 20.0);

        assertTrue(world.placeMine(minePosition));
        assertTrue(world.spawnAdmin(minePosition));
        Ghost ghost = world.getGhost().get();

        world.onFrame(frameAt(PLAYER));

        assertTrue(ghost.isStunned());
        assertEquals(config.getMineStunDurationS(), ghost.getStunRemainingS(), 0.0);
        assertEquals(0, world.getActiveMineCount());
        assertEquals(GameState.TRACKING, session.getState());
    }

    @Test
    public void captureRemainsPossibleAfterMineStun() {
        FakeClock clock = new FakeClock();
        GameConfig config = new GameConfig.Builder().setScreamerEnabled(false).build();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        LatLon minePosition = destination(0.0, 10.0);

        assertTrue(world.placeMine(minePosition));
        assertTrue(world.spawnAdmin(minePosition));
        Ghost ghost = world.getGhost().get();
        world.onFrame(frameAt(PLAYER));
        assertTrue(ghost.isStunned());

        world.onFrame(frameAt(destination(0.0, 9.0)));

        assertEquals(GameState.CAPTURE, session.getState());
        assertTrue(ghost.isStunned());
    }

    @Test
    public void exposesActiveMinesWithoutGhostForMap() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertTrue(world.placeMine(PLAYER));

        assertEquals(1, world.getVisibleMines().size());
        assertEquals(PLAYER, world.getVisibleMines().get(0).getPosition());
        assertFalse(world.getVisibleMines().get(0).isTriggered());
        assertFalse(world.getActiveStun().isPresent());
    }

    @Test
    public void exposesStunningMineAndRemainingTimeForMap() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        LatLon minePosition = destination(0.0, 20.0);

        assertTrue(world.placeMine(minePosition));
        assertTrue(world.spawnAdmin(minePosition));
        world.onFrame(frameAt(PLAYER));

        assertEquals(1, world.getVisibleMines().size());
        assertTrue(world.getVisibleMines().get(0).isTriggered());
        assertTrue(world.getActiveStun().isPresent());
        assertEquals(minePosition, world.getActiveStun().get().getMine().getPosition());
        assertEquals(config.getMineStunDurationS(),
                world.getActiveStun().get().getRemainingS(), 0.0);

        world.getGhost().get().advanceStun(config.getMineStunDurationS());

        assertFalse(world.getActiveStun().isPresent());
        assertTrue(world.getVisibleMines().isEmpty());
    }

    @Test
    public void placeMineRejectedDuringCapture() {
        FakeClock clock = new FakeClock();
        GameConfig config = new GameConfig.Builder().setScreamerEnabled(false).build();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        triggerCapture(world);

        assertFalse(world.placeMine(PLAYER));
        assertEquals(0, world.getActiveMineCount());
    }

    @Test
    public void activateLureWithoutGhostIsRejected() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);

        assertFalse(world.activateLure());
        assertFalse(world.isLureActive());
        assertEquals(0.0, world.getLureRemainingS(), 0.0);
    }

    @Test
    public void activateLureRejectedWhileGhostIsStunned() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));
        world.getGhost().get().stun(10.0);

        assertFalse(world.activateLure());
        assertFalse(world.isLureActive());
        assertEquals(0.0, world.getLureRemainingS(), 0.0);
    }

    @Test
    public void activateLureRejectedDuringCapture() {
        FakeClock clock = new FakeClock();
        GameConfig config = new GameConfig.Builder()
                .setScreamerEnabled(false)
                .build();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        triggerCapture(world);

        assertFalse(world.activateLure());
        assertFalse(world.isLureActive());
    }

    @Test
    public void activateLureWhileAlreadyActiveIsRejected() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));

        assertTrue(world.activateLure());
        assertFalse(world.activateLure());

        assertTrue(world.isLureActive());
        assertEquals(config.getLureDurationS(), world.getLureRemainingS(), 0.0);
    }

    @Test
    public void activeLurePullsGhostTowardPlayerDespiteNoise() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> true);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));
        Ghost ghost = world.getGhost().get();

        assertTrue(world.activateLure());
        assertTrue(world.isLureActive());
        assertEquals(config.getLureDurationS(), world.getLureRemainingS(), 0.0);

        world.onFrame(frameAt(PLAYER));

        assertEquals(40.0 - config.getLureSpeedMps() * 0.1,
                distance(PLAYER, ghost.getPosition()), 0.02);
        assertTrue(world.isLureActive());
        assertEquals(config.getLureDurationS() - 0.1,
                world.getLureRemainingS(), 1e-9);
    }

    @Test
    public void lureExpiresAfterConfiguredDuration() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));
        Ghost ghost = world.getGhost().get();
        assertTrue(world.activateLure());

        for (int tick = 0; tick < 79; tick++) {
            world.onFrame(frameAt(PLAYER));
        }
        assertTrue(world.isLureActive());
        assertEquals(0.1, world.getLureRemainingS(), 1e-9);

        world.onFrame(frameAt(PLAYER));
        assertFalse(world.isLureActive());
        assertEquals(0.0, world.getLureRemainingS(), 0.0);

        double before = distance(PLAYER, ghost.getPosition());
        world.onFrame(frameAt(PLAYER));
        double after = distance(PLAYER, ghost.getPosition());
        assertEquals(0.12, after - before, 0.01);
    }

    @Test
    public void lureCanBeActivatedAgainAfterExpiry() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));
        assertTrue(world.activateLure());

        for (int tick = 0; tick < 80; tick++) {
            world.onFrame(frameAt(PLAYER));
        }
        assertFalse(world.isLureActive());

        assertTrue(world.activateLure());
        assertTrue(world.isLureActive());
        assertEquals(config.getLureDurationS(), world.getLureRemainingS(), 0.0);
    }

    @Test
    public void lureTimerContinuesWhileGhostIsStunned() {
        FakeClock clock = new FakeClock();
        GameConfig config = GameConfig.defaults();
        RandomSource random = new FixedRandomSource(0.0);
        GameWorld world = newWorld(config, new GameSession(config, clock, random),
                random, () -> false);
        assertTrue(world.spawnAdmin(destination(0.0, 40.0)));
        Ghost ghost = world.getGhost().get();
        assertTrue(world.activateLure());
        ghost.stun(10.0);

        world.onFrame(frameAt(PLAYER));
        assertTrue(ghost.isStunned());
        assertTrue(world.isLureActive());
        assertEquals(config.getLureDurationS() - 0.1,
                world.getLureRemainingS(), 1e-9);

        for (int tick = 0; tick < 79; tick++) {
            world.onFrame(frameAt(PLAYER));
        }
        assertFalse(world.isLureActive());
        assertEquals(0.0, world.getLureRemainingS(), 0.0);
        assertTrue(ghost.isStunned());
    }

    @Test
    public void lureIsClearedWhenGhostIsCleared() {
        FakeClock clock = new FakeClock();
        GameConfig config = new GameConfig.Builder()
                .setScreamerEnabled(false)
                .build();
        RandomSource random = new FixedRandomSource(0.0);
        GameSession session = new GameSession(config, clock, random);
        GameWorld world = newWorld(config, session, random, () -> false);
        world.onFrame(frameAt(PLAYER));
        assertTrue(world.activateLure());

        world.onFrame(frameAt(destination(0.0, 14.0)));
        assertEquals(GameState.CAPTURE, session.getState());
        assertTrue(world.isLureActive());

        assertTrue(world.completeCapture());

        assertFalse(world.getGhost().isPresent());
        assertFalse(world.isLureActive());
        assertEquals(0.0, world.getLureRemainingS(), 0.0);
    }

    private static LatLon destination(double bearingDeg, double distanceM) {
        return GeoMath.destination(PLAYER, bearingDeg, distanceM, EARTH_RADIUS_M);
    }

    private static void triggerCapture(GameWorld world) {
        world.onFrame(frameAt(PLAYER));
        LatLon nearGhost = GeoMath.destination(PLAYER, 0.0, 14.0, EARTH_RADIUS_M);
        world.onFrame(frameAt(nearGhost));
        assertEquals(GameState.CAPTURE, world.getSession().getState());
    }

    private static GameWorld newWorld(GameConfig config, GameSession session,
                                      RandomSource random, BooleanSupplier noiseAlert) {
        return new GameWorld(config, session, playArea(),
                Collections.singletonList(zone()), random, noiseAlert, SPAWN_ATTEMPTS);
    }

    private static SensorFrame frameAt(LatLon position) {
        return new SensorFrame(new GpsSample(position, 1.0, 0L), null, null, null);
    }

    private static double distance(LatLon from, LatLon to) {
        return GeoMath.haversineDistanceMeters(from, to, EARTH_RADIUS_M);
    }

    private static PlayArea playArea() {
        return new PlayArea(square(-0.01, -0.01, 0.01, 0.01),
                Collections.emptyList(), EARTH_RADIUS_M);
    }

    private static HauntedZone zone() {
        return HauntedZone.circle(PLAYER, 100.0, EARTH_RADIUS_M);
    }

    private static GeoPolygon square(double minLat, double minLon,
                                     double maxLat, double maxLon) {
        return new GeoPolygon(Arrays.asList(
                new LatLon(minLat, minLon),
                new LatLon(minLat, maxLon),
                new LatLon(maxLat, maxLon),
                new LatLon(maxLat, minLon)),
                3, MIN_VERTEX_DISTANCE_M, EARTH_RADIUS_M);
    }

    private static final class FakeClock implements GameClock {

        private long nowMs;

        @Override
        public long nowMs() {
            return nowMs;
        }

        private void advanceMs(long deltaMs) {
            nowMs += deltaMs;
        }
    }

    private static final class FixedRandomSource implements RandomSource {

        private final double value;

        private FixedRandomSource(double value) {
            this.value = value;
        }

        @Override
        public double nextDouble() {
            return value;
        }

        @Override
        public int nextInt(int boundExclusive) {
            throw new UnsupportedOperationException("nextInt not used by GameWorldTest");
        }
    }
}
