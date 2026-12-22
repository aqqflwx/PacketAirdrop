package org.aqqflwx.packetairdrop.scene;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** The mark on the ground: a ring and a six-pointed star that turn in opposite directions. */
final class GroundCircle {

    private static final int RING_INDEX = 30;
    private static final int STAR_INDEX = 50;
    private static final int RING_BARS = 12;
    private static final int STAR_BARS = 6;

    static final float RADIUS = 5;
    private static final float TIGHT_RADIUS = 3.2f;
    private static final float SHOCK_RADIUS = 9;
    private static final int SHOCK_TICKS = 13;
    private static final float HEIGHT = 0.025f;
    /** Almost flat: a thicker bar would show its dark sides. */
    private static final float THICKNESS = 0.01f;
    private static final Quaternionf FLAT = new Quaternionf();

    void addTo(List<Piece> pieces, Moment moment) {
        for (int bar = 0; bar < RING_BARS; bar++) {
            float yaw = bar * 360f / RING_BARS;
            int index = RING_INDEX + bar;
            int delay = bar * 2;
            switch (moment.phase()) {
                case ANNOUNCED -> pieces.add(ring(moment, index, yaw, 4,
                        tick -> ringBar(RADIUS, Easing.out(progress(tick, delay, 12)), 0.1f)));
                case RIFT -> pieces.add(moment.still(index, PieceKind.RING, yaw, Moment.SPIN / 4,
                        ringBar(RADIUS, 1, 0.1f)));
                case FALLING -> pieces.add(ring(moment, index, yaw, 10,
                        tick -> ringBar(lerp(RADIUS, TIGHT_RADIUS, Easing.in(progress(tick, 10, 50))), 1, 0.1f)));
                case IMPACT -> {
                    if (moment.tick() < SHOCK_TICKS) {
                        pieces.add(ring(moment, index, yaw, 3, tick -> {
                            float spread = progress(tick, 0, SHOCK_TICKS);
                            return ringBar(lerp(TIGHT_RADIUS, SHOCK_RADIUS, Easing.out(spread)), 1,
                                    lerp(0.25f, 0.01f, spread));
                        }));
                    }
                }
                default -> {
                }
            }
        }
        for (int bar = 0; bar < STAR_BARS; bar++) {
            float yaw = bar * 360f / STAR_BARS;
            int index = STAR_INDEX + bar;
            int delay = 24 + bar * 3;
            switch (moment.phase()) {
                case ANNOUNCED -> {
                    if (moment.tick() >= 20) {
                        pieces.add(star(moment, index, yaw, tick -> starBar(RADIUS, Easing.out(progress(tick, delay, 14)))));
                    }
                }
                case RIFT -> pieces.add(moment.still(index, PieceKind.STAR, yaw, -Moment.SPIN / 2, starBar(RADIUS, 1)));
                case FALLING -> {
                    // Gone before the copies of blocks appear, otherwise both would not fit into the entity budget
                    if (moment.tick() < GroundWave.APPEAR_TICK) {
                        pieces.add(star(moment, index, yaw, tick -> starBar(
                                lerp(RADIUS, 0.05f, Easing.in(progress(tick, 24, GroundWave.APPEAR_TICK - 24))), 1)));
                    }
                }
                default -> {
                }
            }
        }
    }

    private static Piece ring(Moment moment, int index, float yaw, int step, Moment.Curve curve) {
        return moment.moving(index, PieceKind.RING, yaw, Moment.SPIN / 4, step, 0, curve);
    }

    private static Piece star(Moment moment, int index, float yaw, Moment.Curve curve) {
        return moment.moving(index, PieceKind.STAR, yaw, -Moment.SPIN / 2, 6, 2, curve);
    }

    private static Transform ringBar(float radius, float drawn, float width) {
        float length = 2 * radius * (float) Math.tan(Math.PI / RING_BARS);
        return bar(radius, length * drawn, width);
    }

    /** Sides of two triangles inscribed into the ring. */
    private static Transform starBar(float radius, float drawn) {
        return bar(radius / 2, radius * (float) Math.sqrt(3) * drawn, 0.07f);
    }

    private static Transform bar(float distance, float length, float width) {
        return Transform.centered(new Vector3f(distance, HEIGHT, 0),
                new Vector3f(width, THICKNESS, Math.max(0.01f, length)), FLAT);
    }
}
