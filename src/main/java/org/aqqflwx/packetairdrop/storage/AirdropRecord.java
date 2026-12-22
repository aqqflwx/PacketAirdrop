package org.aqqflwx.packetairdrop.storage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** @param createdAt milliseconds since the epoch */
public record AirdropRecord(@NotNull UUID id, @NotNull String world, int x, int y, int z, long createdAt) {
}
