package org.aqqflwx.packetairdrop.config;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;

/** A usable config plus everything that had to be replaced or skipped to get it. */
public record ConfigResult(@NotNull PluginConfig config, @NotNull @Unmodifiable List<String> problems) {

    public ConfigResult {
        problems = List.copyOf(problems);
    }
}
