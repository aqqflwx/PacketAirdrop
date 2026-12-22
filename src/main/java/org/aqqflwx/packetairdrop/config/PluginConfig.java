package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.message.Messages;
import org.jetbrains.annotations.NotNull;

/** Immutable snapshot of config.yml and messages.yml. */
public record PluginConfig(@NotNull PhaseDurations phases, @NotNull LootTable loot, @NotNull Messages messages) {
}
