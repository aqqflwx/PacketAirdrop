package org.aqqflwx.packetairdrop.loot;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.List;

public record LootTable(@NotNull IntRange rolls, @NotNull @Unmodifiable List<LootEntry> entries) {

    public LootTable {
        entries = List.copyOf(entries);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }
}
