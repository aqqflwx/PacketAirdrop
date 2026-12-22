package org.aqqflwx.packetairdrop.scene;

import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A moment that needs a sound or particles.
 *
 * @param offset   from the block the capsule lands on
 * @param strength from 0 to 1, its meaning depends on the type
 */
public record Cue(@NotNull Type type, @NotNull Vector3fc offset, float strength) {

    public enum Type {
        MARK_APPEARS,
        MARK_BEATS,
        RIFT_OPENS,
        RIFT_BREATHES,
        COCOON_CLOSES,
        FALL_BEGINS,
        FALLS,
        HITS,
        SHARDS_SPREAD,
        HEART_BEATS,
        SHARD_DIMS,
        SHARD_LANDS,
        SHELL_BREAKS,
        BEAM_SHOOTS,
        LOOT_OPENS,
        LOOT_SPARKLES,
        LOOT_TAKEN,
        COLLAPSES,
        VANISHES
    }

    /** At the place where the item of the loot circle is now. */
    public static @NotNull Cue taken(@NotNull Piece item) {
        Vector3f offset = new Quaternionf().rotateY((float) -Math.toRadians(item.yaw()))
                .transform(new Vector3f(item.transform().translation()));
        return new Cue(Type.LOOT_TAKEN, offset, 1);
    }

    static @NotNull Cue at(@NotNull Type type, float height, float strength) {
        return new Cue(type, new Vector3f(0, height, 0), strength);
    }
}
