package org.aqqflwx.packetairdrop.storage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One slot taken by one player.
 *
 * @param legendary whether the claim counts towards {@link PlayerStats#legendaryCount()}
 * @param claimedAt milliseconds since the epoch
 */
public record ClaimRecord(@NotNull UUID airdropId, int slot, @NotNull UUID playerId, @NotNull String playerName,
                          @NotNull String item, int amount, @NotNull String rarity, boolean legendary, long claimedAt) {
}
