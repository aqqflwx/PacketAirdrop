package org.aqqflwx.packetairdrop.loot;

import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

@UtilityClass
public class LootRoller {

    /**
     * Picks entries by weight. The same entry may be picked more than once.
     *
     * @throws IllegalArgumentException if the table is empty
     */
    public @NotNull @Unmodifiable List<RolledLoot> roll(@NotNull LootTable table, @NotNull RandomGenerator random) {
        if (table.isEmpty()) {
            throw new IllegalArgumentException("Loot table is empty");
        }
        // Weights are ints, so only a long is guaranteed to hold their sum
        long totalWeight = table.entries().stream().mapToLong(LootEntry::weight).sum();
        int rolls = table.rolls().pick(random);
        List<RolledLoot> loot = new ArrayList<>(rolls);
        for (int i = 0; i < rolls; i++) {
            LootEntry entry = pick(table.entries(), random.nextLong(totalWeight));
            loot.add(new RolledLoot(entry, entry.amount().pick(random)));
        }
        return List.copyOf(loot);
    }

    private LootEntry pick(List<LootEntry> entries, long point) {
        for (LootEntry entry : entries) {
            point -= entry.weight();
            if (point < 0) {
                return entry;
            }
        }
        throw new IllegalStateException("Point is outside the total weight");
    }
}
