package org.aqqflwx.packetairdrop.location;

import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/** Whether the capsule can land here: firm and fairly even ground under the open sky. */
@UtilityClass
class LandingRule {

    /** The block wave reaches this far, so the ground is checked up to here. */
    static final int REACH = 3;
    private static final int MAX_STEP = 2;

    /** Returns the height of the free block above the ground, or empty if the place is not suitable. */
    @NotNull OptionalInt landingHeight(@NotNull Terrain terrain, int x, int z) {
        Terrain.Surface middle = terrain.surfaceAt(x, z);
        if (middle.kind() != Terrain.Kind.GROUND) {
            return OptionalInt.empty();
        }
        for (int dx = -REACH; dx <= REACH; dx += REACH) {
            for (int dz = -REACH; dz <= REACH; dz += REACH) {
                Terrain.Surface around = terrain.surfaceAt(x + dx, z + dz);
                if (around.kind() != Terrain.Kind.GROUND || Math.abs(around.y() - middle.y()) > MAX_STEP) {
                    return OptionalInt.empty();
                }
            }
        }
        return OptionalInt.of(middle.y() + 1);
    }
}
