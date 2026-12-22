package org.aqqflwx.packetairdrop.loot;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;

/** One line of the loot table. Holds keys, not server objects, so it can be tested without a server. */
public record LootEntry(
        @NotNull NamespacedKey item,
        @NotNull IntRange amount,
        int weight,
        @NotNull Rarity rarity,
        @NotNull @Unmodifiable Map<NamespacedKey, Integer> enchantments
) {

    public LootEntry {
        if (weight < 1) {
            throw new IllegalArgumentException("Weight must be positive: " + weight);
        }
        enchantments = Map.copyOf(enchantments);
    }
}
