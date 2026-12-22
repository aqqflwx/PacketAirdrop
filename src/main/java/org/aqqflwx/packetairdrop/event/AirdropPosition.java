package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

/** Block the capsule lands on. */
public record AirdropPosition(@NotNull String world, int x, int y, int z) {
}
