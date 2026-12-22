package org.aqqflwx.packetairdrop.loot;

import org.jetbrains.annotations.NotNull;

/** A loot entry that was picked for an airdrop, with its final amount. */
public record RolledLoot(@NotNull LootEntry entry, int amount) {
}
