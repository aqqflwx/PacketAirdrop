package org.aqqflwx.packetairdrop.location;

import org.jetbrains.annotations.NotNull;

/** What a column of blocks looks like from the sky. */
interface Terrain {

    enum Kind {
        GROUND,
        LIQUID,
        /** Leaves, cactus, magma and everything else the capsule should not stand on. */
        UNSUITABLE
    }

    /** @param y height of the top block, plants not counted */
    record Surface(@NotNull Kind kind, int y) {
    }

    @NotNull Surface surfaceAt(int x, int z);
}
