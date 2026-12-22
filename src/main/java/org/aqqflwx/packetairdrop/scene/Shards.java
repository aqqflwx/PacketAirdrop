package org.aqqflwx.packetairdrop.scene;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/**
 * Twelve shards: the crown of the rift, then the cocoon, then the timer orbiting the capsule. All of them stand in
 * one point and orbit only by turning around it, so the client draws real arcs.
 */
@RequiredArgsConstructor
final class Shards {

    static final int COUNT = 12;
    static final int FIRST_INDEX = 10;
    static final int DROP_TICKS = 12;
    /** A shard goes out this long before it drops. */
    static final int DIM_TICKS = 12;
    static final int SPREAD_TICK = 9;
    static final float ORBIT_RADIUS = 2.3f;

    private static final float RIFT_RADIUS = 8.5f;
    private static final float LEAN = 14;
    private static final float THICKNESS = 0.26f;
    /** How deep the lower edge of an orbiting shard goes into the ground, so that no gap is visible. */
    private static final float DEPTH = 0.04f;

    private final Capsule capsule;
    private final float riftHeight;
    private final int sealedTicks;

    /** The last shard drops exactly when {@code SEALED} ends. */
    int dropTick(int shard) {
        return (int) ((shard + 1L) * sealedTicks / COUNT);
    }

    void addTo(List<Piece> pieces, Moment moment) {
        for (int shard = 0; shard < COUNT; shard++) {
            int number = shard;
            switch (moment.phase()) {
                case RIFT -> pieces.add(piece(moment, shard, PieceKind.SHARD, 4, 2,
                        tick -> crown(Easing.outBack(progress(tick, 4 + number % 3 * 3, 34)))));
                // No overlap while closing: it would soften the snap
                case FALLING -> pieces.add(piece(moment, shard, PieceKind.SHARD, 4,
                        moment.tick() < Capsule.COCOON_CLOSED_TICK ? 0 : 2,
                        tick -> crown(1).interpolate(cocoon(number, capsule.height(moment.phase(), tick)),
                                        Easing.inBack(progress(tick, 0, Capsule.COCOON_CLOSED_TICK)))
                                .turned(capsule.twist(moment.phase(), tick))));
                case HOVER -> pieces.add(piece(moment, shard, PieceKind.SHARD, 4, 2,
                        tick -> cocoon(number, capsule.height(moment.phase(), tick))));
                case IMPACT -> pieces.add(piece(moment, shard, PieceKind.SHARD, 3, 0,
                        tick -> cocoon(number, capsule.height(moment.phase(), tick)).interpolate(orbiting(number),
                                Easing.outBack(progress(tick, SPREAD_TICK, 18)))));
                case SEALED -> addTimer(pieces, moment, shard, dropTick(shard));
                case BLOOM -> {
                    if (shard == COUNT - 1) {
                        addTimer(pieces, moment, shard, 0);
                    }
                }
                default -> {
                }
            }
        }
    }

    private void addTimer(List<Piece> pieces, Moment moment, int shard, int dropTick) {
        if (moment.tick() >= dropTick + DROP_TICKS) {
            return;
        }
        PieceKind kind = moment.tick() < dropTick - DIM_TICKS ? PieceKind.SHARD : PieceKind.SHARD_DIM;
        pieces.add(moment.tick() < dropTick
                ? moment.still(FIRST_INDEX + shard, kind, yaw(shard), Moment.SPIN, orbiting(shard))
                : piece(moment, shard, kind, 4, 0, tick -> dropped(shard, progress(tick, dropTick, DROP_TICKS))));
    }

    private static Piece piece(Moment moment, int shard, PieceKind kind, int step, int overlap, Moment.Curve curve) {
        return moment.moving(FIRST_INDEX + shard, kind, yaw(shard), Moment.SPIN, step, overlap, curve);
    }

    static float yaw(int shard) {
        return shard * 360f / COUNT;
    }

    /** Pointing outwards and slightly down around the rift. */
    private Transform crown(float opened) {
        float size = Math.max(0.02f, opened);
        return Transform.centered(new Vector3f(RIFT_RADIUS * opened, riftHeight, 0),
                new Vector3f(0.7f * size, 5 * size, 0.7f * size), tilt(-112));
    }

    /** Half of the shards meet in a point below, the others flare above them like a crown. */
    private static Transform cocoon(int shard, float height) {
        boolean point = shard % 2 == 0;
        return Transform.centered(new Vector3f(point ? 0.5f : 0.8f, height + (point ? -0.05f : 0.9f), 0),
                new Vector3f(0.28f, point ? 2.7f : 2.1f, 0.42f), tilt(point ? -16 : -25));
    }

    private static Transform orbiting(int shard) {
        return dropped(shard, 0);
    }

    private static Transform dropped(int shard, float progress) {
        float length = shard % 2 == 0 ? 1.5f : 1.15f;
        float size = 1 - 0.85f * Easing.in(progress);
        double lean = Math.toRadians(LEAN);
        float standing = (float) (length * Math.cos(lean) + THICKNESS * Math.sin(lean)) / 2 - DEPTH;
        return Transform.centered(
                new Vector3f(ORBIT_RADIUS, lerp(standing, 0.1f, Easing.in(progress)), 0),
                new Vector3f(THICKNESS * size, length * size, THICKNESS * size), tilt(-LEAN - 76 * progress));
    }

    /** Negative angles lean the top away from the middle. */
    private static Quaternionf tilt(float degrees) {
        return new Quaternionf().rotateZ((float) Math.toRadians(degrees));
    }
}
