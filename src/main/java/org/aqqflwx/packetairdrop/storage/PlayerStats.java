package org.aqqflwx.packetairdrop.storage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** @param itemsClaimed number of claimed slots: a whole stack counts as one */
public record PlayerStats(@NotNull UUID playerId, @NotNull String playerName, int itemsClaimed, int legendaryCount) {
}
