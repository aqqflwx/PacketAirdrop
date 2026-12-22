package org.aqqflwx.packetairdrop.scene;

import lombok.RequiredArgsConstructor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** Loot that rises from the flower and circles above it, neighbours bobbing in turn. */
@RequiredArgsConstructor
public final class LootOrbit {

    public static final int FIRST_INDEX = 100;
    /** More would not fit into the entity budget of the calm phases. */
    public static final int MAX_ITEMS = 12;

    private static final float SIZE = 0.75f;
    private static final float HEIGHT = 2.35f;
    private static final float BOB = 0.13f;
    /** Same as the interval of yaw keyframes, so both go in one bundle. */
    private static final int BOB_TICKS = SpinKeyframes.INTERVAL;

    private final int items;

    void addTo(List<Piece> pieces, Moment moment) {
        for (int item = 0; item < items; item++) {
            float side = item % 2 == 0 ? 1 : -1;
            float delay = 16 + 8f * item / items;
            switch (moment.phase()) {
                case BLOOM -> {
                    if (moment.tick() >= 14) {
                        add(pieces, moment, item, 4, 2, tick -> {
                            float p = progress(tick, delay, 15);
                            return item(radius() * Easing.out(p), lerp(1.1f, HEIGHT + BOB * side, Easing.outBack(p)),
                                    SIZE * Easing.out(p));
                        });
                    }
                }
                case OPEN -> add(pieces, moment, item, BOB_TICKS, 0, tick -> item(radius(),
                        HEIGHT + BOB * side * (float) Math.cos(Math.PI * tick / BOB_TICKS), SIZE));
                case COLLAPSE -> {
                    if (moment.tick() < 20) {
                        add(pieces, moment, item, 4, 2, tick -> {
                            float p = progress(tick, 0, 20);
                            return item(radius() * (1 - Easing.in(p)), lerp(HEIGHT + BOB * side, 1.1f, Easing.inBack(p)),
                                    SIZE * (1 - Easing.in(p))).turned(150 * Easing.in(p));
                        });
                    }
                }
                default -> {
                }
            }
        }
    }

    private float radius() {
        return items <= 6 ? 1.25f : 1.7f;
    }

    private void add(List<Piece> pieces, Moment moment, int item, int step, int overlap, Moment.Curve curve) {
        pieces.add(moment.moving(FIRST_INDEX + item, PieceKind.ITEM, item * 360f / items, Moment.SPIN / 2,
                step, overlap, curve));
    }

    /** Item displays are centred by the client, unlike block displays. The item faces away from the middle. */
    private static Transform item(float radius, float height, float size) {
        return new Transform(new Vector3f(radius, height, 0), new Vector3f(Math.max(0.01f, size)),
                new Quaternionf().rotateY((float) Math.toRadians(90)));
    }
}
