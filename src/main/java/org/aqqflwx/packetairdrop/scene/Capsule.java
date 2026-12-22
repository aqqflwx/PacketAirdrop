package org.aqqflwx.packetairdrop.scene;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** The glowing core in its glass shell and the streak it leaves while falling. */
@RequiredArgsConstructor
final class Capsule {

    static final int CORE_INDEX = 0;
    static final int SHELL_INDEX = 1;
    private static final int TRAIL_INDEX = 60;

    /** Height of the middle when the lower corner of the shell is stuck slightly into the ground. */
    static final float RESTING_HEIGHT = 0.85f;
    private static final float HOVER_HEIGHT = 3 + RESTING_HEIGHT;

    static final int COCOON_CLOSED_TICK = 16;
    static final int HIT_TICK = 3;
    static final int HEARTBEAT_PERIOD = 40;
    static final int SHELL_BREAKS_TICK = 6;

    private static final int TRAIL_LENGTH = 5;
    private static final float CORE_SIZE = 0.6f;
    private static final float SHELL_SIZE = 1.1f;
    /** While the shell is squeezed by the shards. */
    private static final float TIGHT_SHELL = 0.7f;

    /** A cube balancing on its corner. */
    private static final Quaternionf ON_CORNER = new Quaternionf()
            .rotateX((float) Math.atan(Math.sqrt(0.5))).rotateZ((float) Math.toRadians(45));

    private final float riftHeight;

    /** Height of the middle of the capsule. */
    float height(AirdropPhase phase, float tick) {
        return switch (phase) {
            case ANNOUNCED, RIFT -> riftHeight;
            case FALLING -> lerp(riftHeight, HOVER_HEIGHT,
                    (float) Math.pow(progress(tick, COCOON_CLOSED_TICK, 60 - COCOON_CLOSED_TICK), 2.2));
            case HOVER -> HOVER_HEIGHT;
            case IMPACT -> lerp(HOVER_HEIGHT, RESTING_HEIGHT, Easing.in(progress(tick, 0, HIT_TICK)));
            default -> RESTING_HEIGHT;
        };
    }

    /** One full extra turn during the fall. */
    float twist(AirdropPhase phase, float tick) {
        float fallen = phase == AirdropPhase.FALLING
                ? progress(tick, COCOON_CLOSED_TICK, 60 - COCOON_CLOSED_TICK) : 0;
        return fallen == 1 ? 0 : 360 * Easing.in(fallen);
    }

    void addTo(List<Piece> pieces, Moment moment) {
        switch (moment.phase()) {
            case FALLING -> {
                addCore(pieces, moment, 4, 2, tick -> grown(tick, 8, 8), tick -> TIGHT_SHELL * grown(tick, 8, 8));
                addTrail(pieces, moment);
            }
            case HOVER -> {
                addCore(pieces, moment, 4, 2, tick -> 1, tick -> TIGHT_SHELL);
                addTrail(pieces, moment);
            }
            case IMPACT -> {
                addCore(pieces, moment, HIT_TICK, 0, tick -> 1,
                        tick -> lerp(TIGHT_SHELL, 1, Easing.outBack(progress(tick, Shards.SPREAD_TICK, 12))));
                addTrail(pieces, moment);
            }
            case SEALED -> {
                pieces.add(moment.moving(CORE_INDEX, PieceKind.CORE, 0, -Moment.SPIN / 2, 4, 0,
                        tick -> cube(RESTING_HEIGHT, CORE_SIZE * (1 + 0.3f * Easing.beat(tick % HEARTBEAT_PERIOD)))));
                pieces.add(moment.still(SHELL_INDEX, PieceKind.SHELL, 0, Moment.SPIN / 2,
                        cube(RESTING_HEIGHT, SHELL_SIZE)));
            }
            case BLOOM -> {
                pieces.add(moment.moving(CORE_INDEX, PieceKind.CORE, 0, -Moment.SPIN / 2, 4, 2, tick -> {
                    float opened = Easing.inOut(progress(tick, 8, 20));
                    return cube(lerp(RESTING_HEIGHT, 1.1f, opened), lerp(CORE_SIZE, 0.45f, opened));
                }));
                if (moment.tick() < SHELL_BREAKS_TICK + 4) {
                    pieces.add(moment.moving(SHELL_INDEX, PieceKind.SHELL, 0, Moment.SPIN / 2, 2, 0,
                            tick -> cube(RESTING_HEIGHT, tick <= SHELL_BREAKS_TICK
                                    ? lerp(SHELL_SIZE, 1.35f, progress(tick, 0, SHELL_BREAKS_TICK))
                                    : lerp(1.35f, 0.01f, progress(tick, SHELL_BREAKS_TICK, 4)))));
                }
            }
            case OPEN -> pieces.add(moment.still(CORE_INDEX, PieceKind.CORE, 0, -Moment.SPIN / 2, cube(1.1f, 0.45f)));
            case COLLAPSE -> {
                if (moment.tick() < RiftScene.VANISH_TICK) {
                    pieces.add(moment.moving(CORE_INDEX, PieceKind.CORE, 0, -Moment.SPIN / 2, 2, 0,
                            tick -> cube(1.1f, tick <= 26
                                    ? lerp(0.45f, 1.15f, Easing.in(progress(tick, 10, 16)))
                                    : lerp(1.15f, 0.01f, progress(tick, 26, RiftScene.VANISH_TICK - 26)))));
                }
            }
            default -> {
            }
        }
    }

    private void addCore(List<Piece> pieces, Moment moment, int step, int overlap, Size core, Size shell) {
        pieces.add(moment.moving(CORE_INDEX, PieceKind.CORE, 0, -Moment.SPIN / 2, step, overlap,
                tick -> cube(height(moment.phase(), tick), CORE_SIZE * core.at(tick))));
        pieces.add(moment.moving(SHELL_INDEX, PieceKind.SHELL, 0, Moment.SPIN / 2, step, overlap,
                tick -> cube(height(moment.phase(), tick), SHELL_SIZE * shell.at(tick))));
    }

    /** Each link repeats the path of the capsule a little later. In {@code HOVER} they hang in the air. */
    private void addTrail(List<Piece> pieces, Moment moment) {
        for (int link = 0; link < TRAIL_LENGTH; link++) {
            int delay = 2 * (link + 1);
            float width = 0.6f * (1 - link / (TRAIL_LENGTH + 1f));
            int index = TRAIL_INDEX + link;
            switch (moment.phase()) {
                case FALLING -> {
                    if (moment.tick() >= COCOON_CLOSED_TICK) {
                        pieces.add(moment.moving(index, PieceKind.TRAIL, 0, 0, 4, 2, tick -> streak(
                                height(AirdropPhase.FALLING, tick - delay), width * grown(tick, 20, 10))));
                    }
                }
                case HOVER -> pieces.add(moment.still(index, PieceKind.TRAIL, 0, 0,
                        streak(height(AirdropPhase.FALLING, 60 - delay), width)));
                case IMPACT -> {
                    if (moment.tick() < 9) {
                        pieces.add(moment.moving(index, PieceKind.TRAIL, 0, 0, 3, 0, tick -> streak(
                                lerp(height(AirdropPhase.FALLING, 60 - delay), RESTING_HEIGHT, progress(tick, 0, 9)),
                                width * (1 - 0.95f * progress(tick, 0, 9)))));
                    }
                }
                default -> {
                }
            }
        }
    }

    private interface Size {
        float at(float tick);
    }

    private static float grown(float tick, float start, float length) {
        return Math.max(0.01f, progress(tick, start, length));
    }

    private static Transform cube(float height, float size) {
        return Transform.centered(new Vector3f(0, height, 0), new Vector3f(size), ON_CORNER);
    }

    private static Transform streak(float height, float width) {
        return Transform.centered(new Vector3f(0, height + 1.5f, 0), new Vector3f(width, width * 7, width),
                new Quaternionf().rotateY((float) Math.toRadians(45)));
    }
}
