package org.aqqflwx.packetairdrop.scene;

import lombok.RequiredArgsConstructor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** The hole in the sky: three black squares make a jagged disc, three bright ones above show as its burning edge. */
@RequiredArgsConstructor
final class RiftDisc {

    private static final int VOID_INDEX = 70;
    private static final int EDGE_INDEX = 73;
    private static final int LAYERS = 3;
    private static final float VOID_SIDE = 8.4f;
    private static final float EDGE_SIDE = 9.4f;
    private static final Quaternionf FLAT = new Quaternionf();

    private final float riftHeight;

    void addTo(List<Piece> pieces, Moment moment) {
        for (int layer = 0; layer < LAYERS; layer++) {
            // Slightly different heights keep the overlapping layers from flickering
            float lift = layer * 0.03f;
            switch (moment.phase()) {
                case RIFT -> add(pieces, moment, layer, lift, tick -> Easing.outBack(progress(tick, 6, 36)));
                case FALLING -> {
                    if (moment.tick() < 40) {
                        add(pieces, moment, layer, lift, tick -> 1 - Easing.inBack(progress(tick, 18, 22)));
                    }
                }
                default -> {
                }
            }
        }
    }

    private interface Openness {
        float at(float tick);
    }

    private void add(List<Piece> pieces, Moment moment, int layer, float lift, Openness openness) {
        float yaw = layer * 90f / LAYERS;
        pieces.add(moment.moving(VOID_INDEX + layer, PieceKind.RIFT_VOID, yaw, -Moment.SPIN / 2, 4, 2,
                tick -> plate(riftHeight + lift, VOID_SIDE * openness.at(tick))));
        pieces.add(moment.moving(EDGE_INDEX + layer, PieceKind.RIFT_EDGE, yaw, Moment.SPIN, 4, 2,
                tick -> plate(riftHeight + 0.3f + lift, EDGE_SIDE * openness.at(tick))));
    }

    private static Transform plate(float height, float side) {
        float size = Math.max(0.02f, side);
        return Transform.centered(new Vector3f(0, height, 0), new Vector3f(size, 0.1f, size), FLAT);
    }
}
