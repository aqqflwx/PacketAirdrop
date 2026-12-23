package org.aqqflwx.packetairdrop.location;

import org.jetbrains.annotations.NotNull;

/** @param generateChunks whether the capsule may land where nobody has ever been */
public record RandomSettings(@NotNull String world, int centerX, int centerZ, int minRadius, int maxRadius,
                             int maxAttempts, boolean generateChunks) {
}
