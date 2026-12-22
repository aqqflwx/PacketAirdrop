package org.aqqflwx.packetairdrop.scene;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SceneProgressTest {

    private static final Transform HERE = Transform.centered(new Vector3f(), new Vector3f(1), new Quaternionf());
    private static final Transform THERE = Transform.centered(new Vector3f(5), new Vector3f(1), new Quaternionf());

    private final SceneProgress progress = new SceneProgress();

    @Test
    void restingPieceIsSentOnce() {
        Piece piece = new Piece(1, PieceKind.CORE, 0, 0, HERE, HERE, 0);

        assertEquals(List.of(piece), progress.advance(List.of(piece), 0).spawned());
        for (int tick = 1; tick < 100; tick++) {
            assertEquals(0, progress.advance(List.of(piece), tick).packets());
        }
    }

    @Test
    void newPieceWaitsBeforeItsFirstMove() {
        Piece piece = new Piece(1, PieceKind.CORE, 0, 0, HERE, THERE, 10);

        progress.advance(List.of(piece), 0);

        assertEquals(List.of(), progress.advance(List.of(piece), 1).moved());
        assertEquals(List.of(piece), progress.advance(List.of(piece), 2).moved());
        assertEquals(List.of(), progress.advance(List.of(piece), 3).moved());
    }

    @Test
    void turnIsRepeatedEveryKeyframeAndWhenSpeedChanges() {
        Piece turning = new Piece(1, PieceKind.CORE, 0, 1, HERE, HERE, 0);
        Piece stopped = new Piece(1, PieceKind.CORE, 0, 0, HERE, HERE, 0);

        progress.advance(List.of(turning), 5);
        assertEquals(List.of(), progress.advance(List.of(turning), 6).turned());
        assertEquals(List.of(turning), progress.advance(List.of(turning), SpinKeyframes.INTERVAL).turned());
        assertEquals(List.of(stopped), progress.advance(List.of(stopped), SpinKeyframes.INTERVAL + 1).turned());
        assertEquals(List.of(), progress.advance(List.of(stopped), SpinKeyframes.INTERVAL * 2).turned());
    }

    @Test
    void reportsNewKindAndRemoval() {
        Piece bright = new Piece(1, PieceKind.SHARD, 0, 0, HERE, HERE, 0);
        Piece dim = new Piece(1, PieceKind.SHARD_DIM, 0, 0, HERE, HERE, 0);

        progress.advance(List.of(bright), 0);

        assertEquals(List.of(dim), progress.advance(List.of(dim), 1).restyled());
        assertEquals(List.of(1), progress.advance(List.of(), 2).removed());
        assertEquals(List.of(bright), progress.advance(List.of(bright), 3).spawned());
    }
}
