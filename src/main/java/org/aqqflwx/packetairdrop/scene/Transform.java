package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Offset, size and rotation of a display relative to its entity. */
public record Transform(@NotNull Vector3fc translation, @NotNull Vector3fc scale, @NotNull Quaternionfc rotation) {

    /** A block display grows from its corner, so the offset is shifted to put the middle of the block at {@code center}. */
    public static @NotNull Transform centered(@NotNull Vector3fc center, @NotNull Vector3fc scale,
                                              @NotNull Quaternionfc rotation) {
        return hinged(center, scale, rotation, 0.5f);
    }

    /** Like {@link #centered}, but {@code point} is the middle of the bottom face, and the block turns around it. */
    public static @NotNull Transform standing(@NotNull Vector3fc point, @NotNull Vector3fc scale,
                                              @NotNull Quaternionfc rotation) {
        return hinged(point, scale, rotation, 0);
    }

    private static Transform hinged(Vector3fc point, Vector3fc scale, Quaternionfc rotation, float pivotHeight) {
        Vector3f pivot = rotation.transform(new Vector3f(scale).mul(0.5f, pivotHeight, 0.5f));
        return new Transform(new Vector3f(point).sub(pivot), scale, rotation);
    }

    /** Same formula as the client uses, so the result matches what other viewers see at that moment. */
    public @NotNull Transform interpolate(@NotNull Transform target, float progress) {
        return new Transform(
                translation.lerp(target.translation, progress, new Vector3f()),
                scale.lerp(target.scale, progress, new Vector3f()),
                rotation.slerp(target.rotation, progress, new Quaternionf()));
    }

    /** Turned around the vertical axis of the scene. */
    public @NotNull Transform turned(float degrees) {
        if (degrees == 0) {
            return this;
        }
        Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(degrees));
        return new Transform(turn.transform(new Vector3f(translation)), scale, turn.mul(rotation, new Quaternionf()));
    }
}
