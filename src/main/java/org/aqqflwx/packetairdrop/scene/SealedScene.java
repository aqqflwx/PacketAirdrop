package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The core with shards orbiting it. The shards are the timer: they drop one by one at equal intervals.
 * All pieces share one anchor, the middle of the core, and orbit only by turning around it.
 */
public final class SealedScene {

    public static final int SHARDS = 12;
    /** Height of the anchor above the ground: the lower corner of the core is stuck slightly into it. */
    public static final float CORE_HEIGHT = 0.9f;
    static final int DROP_TICKS = 12;

    /** Yaw is sent as 1/256 of a turn, so whole steps per tick keep the speed even. */
    private static final float YAW_STEP = 360f / 256;
    private static final float SHARD_SPIN = YAW_STEP;
    private static final float CORE_SPIN = -YAW_STEP / 2;

    private static final float ORBIT_RADIUS = 2.2f;
    private static final Vector3f SHARD_SIZE = new Vector3f(0.3f, 1.4f, 0.3f);
    private static final Quaternionf SHARD_TILT = new Quaternionf().rotateZ((float) Math.toRadians(-15));

    /** A cube balancing on its corner. */
    private static final Transform CORE = Transform.centered(new Vector3f(), new Vector3f(1.1f),
            new Quaternionf().rotateX((float) Math.atan(Math.sqrt(0.5))).rotateZ((float) Math.toRadians(45)));
    private static final Transform HANGING = Transform.centered(
            new Vector3f(ORBIT_RADIUS, 0, 0), SHARD_SIZE, SHARD_TILT);
    private static final Transform DROPPED = Transform.centered(
            new Vector3f(ORBIT_RADIUS, -CORE_HEIGHT, 0), new Vector3f(SHARD_SIZE).mul(0.1f), SHARD_TILT);

    private final int duration;

    public SealedScene(int duration) {
        this.duration = duration;
    }

    /** Pure function of the tick, so a viewer who comes late gets the same picture as everyone else. */
    public @NotNull @Unmodifiable List<Piece> at(int tick) {
        List<Piece> pieces = new ArrayList<>(SHARDS + 1);
        pieces.add(new Piece(SHARDS, PieceKind.CORE, Piece.wrapDegrees(CORE_SPIN * tick), CORE_SPIN, CORE, CORE, 0));
        for (int shard = 0; shard < SHARDS; shard++) {
            int dropping = tick - dropTick(shard);
            if (dropping >= DROP_TICKS) {
                continue;
            }
            float yaw = Piece.wrapDegrees(shard * 360f / SHARDS + SHARD_SPIN * tick);
            pieces.add(dropping < 0
                    ? new Piece(shard, PieceKind.SHARD, yaw, SHARD_SPIN, HANGING, HANGING, 0)
                    : new Piece(shard, PieceKind.SHARD, yaw, SHARD_SPIN,
                            HANGING.interpolate(DROPPED, (float) dropping / DROP_TICKS), DROPPED,
                            DROP_TICKS - dropping));
        }
        return List.copyOf(pieces);
    }

    /** The last shard drops exactly when the phase ends. */
    int dropTick(int shard) {
        return (shard + 1) * duration / SHARDS;
    }
}
