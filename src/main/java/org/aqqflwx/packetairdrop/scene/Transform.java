package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Offset, size and rotation of a block display relative to its entity. */
public record Transform(@NotNull Vector3fc translation, @NotNull Vector3fc scale, @NotNull Quaternionfc rotation) {

    /** A block display grows from its corner, so the offset is shifted to put the middle of the block at {@code center}. */
    public static @NotNull Transform centered(@NotNull Vector3fc center, @NotNull Vector3fc scale,
                                              @NotNull Quaternionfc rotation) {
        Vector3f halfSize = rotation.transform(new Vector3f(scale).mul(0.5f));
        return new Transform(new Vector3f(center).sub(halfSize), scale, rotation);
    }

    /** Same formula as the client uses, so the result matches what other viewers see at that moment. */
    public @NotNull Transform interpolate(@NotNull Transform target, float progress) {
        return new Transform(
                translation.lerp(target.translation, progress, new Vector3f()),
                scale.lerp(target.scale, progress, new Vector3f()),
                rotation.slerp(target.rotation, progress, new Quaternionf()));
    }
}
