package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;

/**
 * Exact state of one scene entity at one tick, plus where it is heading.
 *
 * @param index         identifies the piece for as long as it exists
 * @param yaw           degrees, from 0 inclusive to 360 exclusive
 * @param spin          degrees per tick
 * @param target        transform it will have in {@code ticksToTarget} ticks; equals {@code transform} when at rest
 * @param ticksToTarget 0 when at rest
 */
public record Piece(int index, @NotNull PieceKind kind, float yaw, float spin,
                    @NotNull Transform transform, @NotNull Transform target, int ticksToTarget) {

    public float yawIn(int ticks) {
        return wrapDegrees(yaw + spin * ticks);
    }

    static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360;
        return wrapped < 0 ? wrapped + 360 : wrapped;
    }
}
