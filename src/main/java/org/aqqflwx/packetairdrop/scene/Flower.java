package org.aqqflwx.packetairdrop.scene;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** Two layers of petals that open around the core. */
final class Flower {

    private static final int FIRST_INDEX = 80;
    private static final int PETALS = 6;
    private static final float CLOSED_TILT = 10;

    void addTo(List<Piece> pieces, Moment moment) {
        for (int petal = 0; petal < PETALS * 2; petal++) {
            boolean outer = petal < PETALS;
            float yaw = petal * 360f / PETALS + (outer ? 0 : 180f / PETALS);
            PieceKind kind = outer ? PieceKind.PETAL : PieceKind.PETAL_INNER;
            int index = FIRST_INDEX + petal;
            int delay = outer ? 10 : 14;
            switch (moment.phase()) {
                case BLOOM -> pieces.add(moment.moving(index, kind, yaw, 0, 4, 2, tick -> petal(outer,
                        Easing.out(progress(tick, 2, 10)), Easing.outBack(progress(tick, delay, 24)))));
                case OPEN -> pieces.add(moment.still(index, kind, yaw, 0, petal(outer, 1, 1)));
                case COLLAPSE -> {
                    if (moment.tick() < 26) {
                        pieces.add(moment.moving(index, kind, yaw, 0, 4, 2, tick -> petal(outer,
                                1 - Easing.in(progress(tick, 12, 14)), 1 - Easing.inOut(progress(tick, 2, 16)))));
                    }
                }
                default -> {
                }
            }
        }
    }

    private static Transform petal(boolean outer, float grown, float opened) {
        float size = Math.max(0.01f, grown);
        float tilt = lerp(CLOSED_TILT, outer ? -64 : -34, opened);
        return Transform.standing(new Vector3f(outer ? 0.42f : 0.34f, 0.08f, 0),
                new Vector3f(0.08f, (outer ? 1.75f : 1.35f) * size, (outer ? 0.8f : 0.55f) * size),
                new Quaternionf().rotateZ((float) Math.toRadians(tilt)));
    }
}
