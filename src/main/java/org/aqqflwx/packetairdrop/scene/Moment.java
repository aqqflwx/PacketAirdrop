package org.aqqflwx.packetairdrop.scene;

import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.jetbrains.annotations.NotNull;

/**
 * A tick of a phase, with helpers that build pieces for it.
 *
 * @param turning how many ticks the scene has been turning since the airdrop began, {@code HOVER} excluded
 */
record Moment(@NotNull AirdropPhase phase, int tick, int duration, int turning) {

    /** Slowest speed at which yaw, sent as 1/256 of a turn, still changes by whole steps per keyframe. */
    static final float SPIN = 360f / 256;
    /** All spins are {@link #SPIN} divided by 1, 2 or 4, so everything repeats after this many ticks. */
    private static final int TURN_PERIOD = 1024;

    interface Curve {
        @NotNull Transform at(float tick);
    }

    /** From 0 at {@code start} to 1 at {@code start + length}. */
    static float progress(float tick, float start, float length) {
        return Math.clamp((tick - start) / length, 0, 1);
    }

    @NotNull Piece still(int index, @NotNull PieceKind kind, float yaw, float spin, @NotNull Transform transform) {
        return new Piece(index, kind, yawNow(yaw, spin), spinNow(spin), transform, transform, 0);
    }

    /**
     * Cuts a smooth curve into straight segments the client can play by itself.
     *
     * @param step    ticks between segments
     * @param overlap how much longer a segment is than the step, which hides network delay
     */
    @NotNull Piece moving(int index, @NotNull PieceKind kind, float yaw, float spin, int step, int overlap,
                          @NotNull Curve curve) {
        int start = tick - tick % step;
        int end = Math.min(start + step + overlap, duration);
        Transform from = curve.at(start);
        Transform target = curve.at(end);
        if (from.equals(target)) {
            return still(index, kind, yaw, spin, target);
        }
        return new Piece(index, kind, yawNow(yaw, spin), spinNow(spin),
                from.interpolate(target, (float) (tick - start) / (end - start)), target, end - tick);
    }

    private float yawNow(float yaw, float spin) {
        return Piece.wrapDegrees(yaw + spin * (turning % TURN_PERIOD));
    }

    private float spinNow(float spin) {
        return phase == AirdropPhase.HOVER ? 0 : spin;
    }
}
