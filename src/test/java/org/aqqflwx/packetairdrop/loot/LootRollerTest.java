package org.aqqflwx.packetairdrop.loot;

import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootRollerTest {

    private static final long SEED = 42;

    @Test
    void sameSeedGivesSameLoot() {
        LootTable table = new LootTable(new IntRange(5, 9), List.of(entry("diamond", 40), entry("apple", 60)));

        assertEquals(LootRoller.roll(table, new Random(SEED)), LootRoller.roll(table, new Random(SEED)));
    }

    @Test
    void picksEntriesInProportionToWeight() {
        LootEntry common = entry("apple", 70);
        LootEntry rare = entry("diamond", 25);
        LootEntry legendary = entry("netherite_sword", 5);
        LootTable table = new LootTable(new IntRange(50_000, 50_000), List.of(common, rare, legendary));

        List<RolledLoot> loot = LootRoller.roll(table, new Random(SEED));

        assertEquals(0.70, share(loot, common), 0.01);
        assertEquals(0.25, share(loot, rare), 0.01);
        assertEquals(0.05, share(loot, legendary), 0.01);
    }

    @Test
    void staysWithinRollAndAmountRanges() {
        LootTable table = new LootTable(new IntRange(2, 4), List.of(entry("diamond", 1)));
        Random random = new Random(SEED);

        for (int i = 0; i < 1000; i++) {
            List<RolledLoot> loot = LootRoller.roll(table, random);
            assertTrue(loot.size() >= 2 && loot.size() <= 4);
            assertTrue(loot.stream().allMatch(item -> item.amount() >= 1 && item.amount() <= 3));
        }
    }

    @Test
    void survivesWeightsThatOverflowInt() {
        LootTable table = new LootTable(new IntRange(100, 100),
                List.of(entry("diamond", Integer.MAX_VALUE), entry("apple", Integer.MAX_VALUE)));

        assertEquals(100, LootRoller.roll(table, new Random(SEED)).size());
    }

    @Test
    void rejectsEmptyTable() {
        LootTable table = new LootTable(new IntRange(1, 1), List.of());

        assertThrows(IllegalArgumentException.class, () -> LootRoller.roll(table, new Random(SEED)));
    }

    private static LootEntry entry(String item, int weight) {
        return new LootEntry(NamespacedKey.minecraft(item), new IntRange(1, 3), weight, Rarity.COMMON, Map.of());
    }

    private static double share(List<RolledLoot> loot, LootEntry entry) {
        return (double) loot.stream().filter(item -> item.entry().equals(entry)).count() / loot.size();
    }
}
