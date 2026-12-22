package org.aqqflwx.packetairdrop.scene;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SealedSceneTest {

    private static final int DURATION = 2400;

    private final SealedScene scene = new SealedScene(DURATION);

    @Test
    void startsWithCoreAndEvenlySpacedShards() {
        List<Piece> pieces = scene.at(0);

        assertEquals(1, pieces.stream().filter(piece -> piece.kind() == PieceKind.CORE).count());
        assertEquals(SealedScene.SHARDS, shards(0).size());
        for (int shard = 0; shard < SealedScene.SHARDS; shard++) {
            assertEquals(shard * 30, shards(0).get(shard).yaw(), 0.001);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 100, 2400, 72000})
    void oneShardDropsPerTwelfthOfThePhase(int duration) {
        SealedScene timed = new SealedScene(duration);

        for (int tick = 0; tick < duration; tick++) {
            int now = tick;
            long hanging = timed.at(tick).stream()
                    .filter(piece -> piece.kind() == PieceKind.SHARD && piece.ticksToTarget() == 0).count();
            long expected = SealedScene.SHARDS
                    - IntStream.range(0, SealedScene.SHARDS)
                    .filter(shard -> (shard + 1) * duration / SealedScene.SHARDS <= now).count();
            assertEquals(expected, hanging, "tick " + tick);
        }
        assertTrue(timed.at(duration - 1).stream()
                .anyMatch(piece -> piece.kind() == PieceKind.SHARD && piece.ticksToTarget() == 0));
    }

    @Test
    void nothingJumpsBetweenTicks() {
        Map<Integer, Piece> previous = byIndex(scene.at(0));
        for (int tick = 1; tick < DURATION; tick++) {
            Map<Integer, Piece> current = byIndex(scene.at(tick));
            assertTrue(previous.keySet().containsAll(current.keySet()), "a piece came back at tick " + tick);
            for (Piece piece : current.values()) {
                Piece before = previous.get(piece.index());
                assertEquals(before.yawIn(1), piece.yaw(), 0.01, "yaw at tick " + tick);
                float moved = new Vector3f(piece.transform().translation())
                        .distance(new Vector3f(before.transform().translation()));
                assertTrue(moved < 0.25, "moved by " + moved + " at tick " + tick);
            }
            previous = current;
        }
    }

    @Test
    void turnsLessThanHalfCirclePerKeyframe() {
        for (Piece piece : scene.at(0)) {
            assertTrue(Math.abs(piece.spin()) * SpinKeyframes.LEAD < 180);
        }
        assertTrue(SpinKeyframes.INTERVAL < SpinKeyframes.LEAD && SpinKeyframes.LEAD <= 59);
    }

    @Test
    void droppingShardReachesItsTargetInTime() {
        int drop = scene.dropTick(0);

        Piece first = shard(0, drop);
        Piece last = shard(0, drop + SealedScene.DROP_TICKS - 1);

        assertEquals(SealedScene.DROP_TICKS, first.ticksToTarget());
        assertEquals(1, last.ticksToTarget());
        assertEquals(first.target(), last.target());
        assertFalse(byIndex(scene.at(drop + SealedScene.DROP_TICKS)).containsKey(0));
    }

    @Test
    void coreStandsOnTheGroundAndShardsHoverJustAboveIt() {
        for (Piece piece : scene.at(0)) {
            float height = SealedScene.CORE_HEIGHT + lowestPoint(piece.transform());
            if (piece.kind() == PieceKind.CORE) {
                assertEquals(-0.05, height, 0.03);
            } else {
                assertEquals(0.2, height, 0.1);
            }
        }
    }

    @Test
    void centeredTransformKeepsTheMiddleInPlace() {
        Vector3f center = new Vector3f(2, -1, 3);
        Vector3f scale = new Vector3f(0.5f, 2, 1);
        Transform transform = Transform.centered(center, scale, new Quaternionf().rotateXYZ(0.3f, 1.2f, -0.7f));

        Vector3f middle = transform.rotation().transform(new Vector3f(0.5f).mul(scale)).add(transform.translation());

        assertTrue(middle.equals(center, 0.0001f), middle::toString);
    }

    private static float lowestPoint(Transform transform) {
        float lowest = Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f point = new Vector3f(corner & 1, corner >> 1 & 1, corner >> 2).mul(transform.scale());
            lowest = Math.min(lowest, transform.rotation().transform(point).add(transform.translation()).y);
        }
        return lowest;
    }

    private List<Piece> shards(int tick) {
        return scene.at(tick).stream().filter(piece -> piece.kind() == PieceKind.SHARD).toList();
    }

    private Piece shard(int index, int tick) {
        return byIndex(scene.at(tick)).get(index);
    }

    private static Map<Integer, Piece> byIndex(List<Piece> pieces) {
        return pieces.stream().collect(Collectors.toMap(Piece::index, Function.identity()));
    }
}
