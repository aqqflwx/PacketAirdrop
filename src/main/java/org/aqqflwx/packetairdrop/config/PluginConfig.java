package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.location.LocationSettings;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.message.Messages;
import org.aqqflwx.packetairdrop.render.VisualSettings;
import org.aqqflwx.packetairdrop.schedule.ScheduleSettings;
import org.aqqflwx.packetairdrop.storage.StorageSettings;
import org.jetbrains.annotations.NotNull;

/** Immutable snapshot of config.yml and messages.yml. */
public record PluginConfig(@NotNull PhaseDurations phases, @NotNull LocationSettings location,
                           @NotNull ScheduleSettings schedule, @NotNull VisualSettings visual, @NotNull LootTable loot,
                           @NotNull Messages messages, @NotNull StorageSettings storage) {
}
