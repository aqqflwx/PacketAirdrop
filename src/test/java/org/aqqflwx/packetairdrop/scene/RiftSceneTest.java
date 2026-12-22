package org.aqqflwx.packetairdrop.scene;

import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

class RiftSceneTest {

    private static final PhaseDurations DURATIONS = PhaseDurations.ofSeconds(60, 120, 90);
    private static final int CALM_ENTITIES = 30;
    private static final int PEAK_ENTITIES = 70;
    private static final int CALM_PACKETS_PER_SECOND = 20;
    /** No cue needs more packets than this in a calm phase, see Effects. */
    private static final int PACKETS_PER_CUE = 2;

    private final RiftScene scene = scene(DURATIONS);

    @ParameterizedTest
    @EnumSource(mode = EXCLUDE, names = {"FINISHED", "ABORTED"})
    void staysWithinEntityBudget(AirdropPhase phase) {
        int limit = isCalm(phase) ? CALM_ENTITIES : PEAK_ENTITIES;
        for (int tick = 0; tick < DURATIONS.ticks(phase); tick++) {
            List<Piece> pieces = scene.at(phase, tick);
            assertTrue(pieces.size() <= limit, phase + " " + tick + ": " + pieces.size());
            assertEquals(pieces.size(), byIndex(pieces).size(), "indexes are not unique");
        }
    }

    @Test
    void calmPhasesStayWithinPacketBudget() {
        SceneProgress progress = new SceneProgress();
        for (AirdropPhase phase = AirdropPhase.ANNOUNCED; !phase.isFinal(); phase = phase.next()) {
            int packets = 0;
            for (int tick = 0; tick < DURATIONS.ticks(phase); tick++) {
                int changed = progress.advance(scene.at(phase, tick), tick).packets();
                packets += changed == 0 ? 0 : changed + 2;
                packets += scene.cuesAt(phase, tick).size() * PACKETS_PER_CUE;
            }
            double perSecond = packets * 20.0 / DURATIONS.ticks(phase);
            if (isCalm(phase)) {
                assertTrue(perSecond <= CALM_PACKETS_PER_SECOND, phase + ": " + perSecond);
            }
        }
    }

    @Test
    void nothingJumpsWithinAndBetweenPhases() {
        Map<Integer, Piece> previous = Map.of();
        for (AirdropPhase phase = AirdropPhase.ANNOUNCED; !phase.isFinal(); phase = phase.next()) {
            for (int tick = 0; tick < DURATIONS.ticks(phase); tick++) {
                Map<Integer, Piece> current = byIndex(scene.at(phase, tick));
                String when = phase + " " + tick;
                // The capsule falls at up to 2.2 blocks per tick
                float limit = switch (phase) {
                    case FALLING, IMPACT -> 3.1f;
                    default -> 1.6f;
                };
                for (Piece piece : current.values()) {
                    Piece before = previous.get(piece.index());
                    if (before != null) {
                        float moved = middle(piece).distance(middle(before));
                        assertTrue(isBeam(piece) || moved < limit, when + ": " + piece.kind() + " moved by " + moved);
                        float turned = Math.abs(Piece.wrapDegrees(piece.yaw() - before.yaw() + 180) - 180);
                        assertTrue(turned <= Moment.SPIN + 0.01, when + ": " + piece.kind() + " turned by " + turned);
                    }
                }
                previous = current;
            }
        }
    }

    @Test
    void capsuleFallsWithoutStoppingAndHitsAtFullSpeed() {
        float previousStep = 0;
        for (int tick = Capsule.COCOON_CLOSED_TICK + 4; tick < DURATIONS.ticks(AirdropPhase.FALLING); tick += 4) {
            float step = coreHeight(AirdropPhase.FALLING, tick - 4) - coreHeight(AirdropPhase.FALLING, tick);
            assertTrue(step > previousStep, "slows down at tick " + tick);
            previousStep = step;
        }
        assertEquals(Capsule.RESTING_HEIGHT, coreHeight(AirdropPhase.IMPACT, 0), 0.001);
        assertEquals(Cue.Type.HITS, scene.cuesAt(AirdropPhase.IMPACT, 0).getFirst().type());
    }

    private float coreHeight(AirdropPhase phase, int tick) {
        return middle(byIndex(scene.at(phase, tick)).get(Capsule.CORE_INDEX)).y;
    }

    @Test
    void turnsLessThanHalfCirclePerKeyframe() {
        assertTrue(Moment.SPIN * SpinKeyframes.LEAD < 180);
        assertTrue(SpinKeyframes.INTERVAL < SpinKeyframes.LEAD && SpinKeyframes.LEAD <= 59);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 120, 3600})
    void oneShardDropsPerTwelfthOfSealed(int seconds) {
        PhaseDurations durations = PhaseDurations.ofSeconds(60, seconds, 90);
        RiftScene timed = scene(durations);
        int duration = durations.ticks(AirdropPhase.SEALED);
        for (int tick = 0; tick < duration; tick += Math.max(1, duration / 500)) {
            int now = tick;
            long hanging = timed.at(AirdropPhase.SEALED, tick).stream()
                    .filter(piece -> piece.index() >= Shards.FIRST_INDEX && piece.index() < Shards.FIRST_INDEX + Shards.COUNT)
                    .filter(piece -> now < (piece.index() - Shards.FIRST_INDEX + 1L) * duration / Shards.COUNT)
                    .count();
            long expected = Shards.COUNT - IntStream.rangeClosed(1, Shards.COUNT)
                    .filter(shard -> (long) shard * duration / Shards.COUNT <= now).count();
            assertEquals(expected, hanging, "tick " + tick);
        }
    }

    @ParameterizedTest
    @CsvSource({"1, 1, 1", "2, 3, 1", "3600, 3600, 3600"})
    void anyDurationGivesDrawablePieces(int announce, int sealed, int open) {
        PhaseDurations durations = PhaseDurations.ofSeconds(announce, sealed, open);
        RiftScene timed = scene(durations);
        for (AirdropPhase phase = AirdropPhase.ANNOUNCED; !phase.isFinal(); phase = phase.next()) {
            int duration = durations.ticks(phase);
            for (int tick = 0; tick < duration; tick += Math.max(1, duration / 300)) {
                timed.cuesAt(phase, tick);
                for (Piece piece : timed.at(phase, tick)) {
                    assertTrue(piece.yaw() >= 0 && piece.yaw() < 360);
                    assertTrue(piece.ticksToTarget() >= 0 && piece.ticksToTarget() <= SpinKeyframes.INTERVAL);
                    for (Transform transform : List.of(piece.transform(), piece.target())) {
                        assertTrue(transform.scale().x() > 0 && transform.scale().y() > 0 && transform.scale().z() > 0,
                                phase + " " + tick + " " + piece);
                        assertTrue(transform.translation().isFinite() && transform.rotation().isFinite());
                    }
                }
            }
        }
    }

    @Test
    void copiesOfBlocksRestInsideRealOnes() {
        for (int tick : new int[]{0, DURATIONS.ticks(AirdropPhase.IMPACT) - 1}) {
            for (Piece piece : scene.at(AirdropPhase.IMPACT, tick)) {
                if (piece.kind() == PieceKind.GROUND) {
                    Vector3f middle = middle(piece);
                    assertEquals(-0.5, middle.y, 0.001);
                    assertEquals(0.98, piece.transform().scale().x(), 0.001);
                    assertTrue(new Quaternionf().equals(piece.transform().rotation(), 0.0001f));
                }
            }
        }
    }

    @Test
    void capsuleLandsOnTheGround() {
        Piece shell = byIndex(scene.at(AirdropPhase.SEALED, 0)).get(Capsule.SHELL_INDEX);

        assertEquals(-0.1, lowestPoint(shell.transform()), 0.05);
    }

    @Test
    void orbitingShardsTouchTheGround() {
        for (Piece piece : scene.at(AirdropPhase.SEALED, 0)) {
            if (piece.kind() == PieceKind.SHARD) {
                assertEquals(-0.04, lowestPoint(piece.transform()), 0.005);
            }
        }
    }

    @Test
    void shardLandsWhereItsEffectIs() {
        int landings = 0;
        for (int tick = 0; tick < DURATIONS.ticks(AirdropPhase.SEALED); tick++) {
            for (Cue cue : scene.cuesAt(AirdropPhase.SEALED, tick)) {
                if (cue.type() == Cue.Type.SHARD_LANDS) {
                    landings++;
                    float distance = scene.at(AirdropPhase.SEALED, tick).stream()
                            .filter(piece -> piece.kind() == PieceKind.SHARD_DIM)
                            .map(RiftSceneTest::middle)
                            .map(middle -> middle.distance(new Vector3f(cue.offset())))
                            .min(Float::compare).orElseThrow();
                    assertTrue(distance < 0.4, "tick " + tick + ": " + distance);
                }
            }
        }
        assertEquals(Shards.COUNT - 1, landings);
    }

    @Test
    void beamShowsTheBestRarity() {
        assertTrue(scene.at(AirdropPhase.OPEN, 0).stream().anyMatch(piece -> piece.kind() == PieceKind.BEAM_LEGENDARY));
    }

    @Test
    void nothingIsLeftAtTheEnd() {
        assertEquals(List.of(), scene.at(AirdropPhase.COLLAPSE, DURATIONS.ticks(AirdropPhase.COLLAPSE) - 1));
    }

    @Test
    void centeredTransformKeepsTheMiddleInPlace() {
        Vector3f center = new Vector3f(2, -1, 3);
        Transform transform = Transform.centered(center, new Vector3f(0.5f, 2, 1),
                new Quaternionf().rotateXYZ(0.3f, 1.2f, -0.7f));

        assertTrue(localMiddle(transform).equals(center, 0.0001f));
    }

    private static RiftScene scene(PhaseDurations durations) {
        List<GroundBlock> ground = new ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int distance = x * x + z * z;
                if (distance > 0 && distance <= GroundWave.RADIUS_SQUARED) {
                    ground.add(new GroundBlock(x, -1, z));
                }
            }
        }
        return new RiftScene(durations, 45, 54, Rarity.LEGENDARY, ground);
    }

    private static boolean isCalm(AirdropPhase phase) {
        return phase == AirdropPhase.ANNOUNCED || phase == AirdropPhase.SEALED || phase == AirdropPhase.OPEN;
    }

    private static boolean isBeam(Piece piece) {
        return piece.kind().name().startsWith("BEAM");
    }

    private static Vector3f middle(Piece piece) {
        Vector3f middle = piece.kind() == PieceKind.ITEM
                ? new Vector3f(piece.transform().translation()) : localMiddle(piece.transform());
        return new Quaternionf().rotateY((float) -Math.toRadians(piece.yaw())).transform(middle);
    }

    private static Vector3f localMiddle(Transform transform) {
        return transform.rotation().transform(new Vector3f(transform.scale()).mul(0.5f)).add(transform.translation());
    }

    private static float lowestPoint(Transform transform) {
        float lowest = Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f point = new Vector3f(corner & 1, corner >> 1 & 1, corner >> 2).mul(transform.scale());
            lowest = Math.min(lowest, transform.rotation().transform(point).add(transform.translation()).y);
        }
        return lowest;
    }

    private static Map<Integer, Piece> byIndex(List<Piece> pieces) {
        return pieces.stream().collect(Collectors.toMap(Piece::index, Function.identity()));
    }
}
