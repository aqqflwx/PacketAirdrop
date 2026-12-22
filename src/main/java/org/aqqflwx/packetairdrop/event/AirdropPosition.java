package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

/** Free block right above the ground, where the capsule comes to rest. */
public record AirdropPosition(@NotNull String world, int x, int y, int z) {
}
