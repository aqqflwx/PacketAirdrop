package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.jetbrains.annotations.NotNull;

/** Immutable snapshot of config.yml. */
public record PluginConfig(@NotNull PhaseDurations phases, @NotNull LootTable loot) {
}
