package org.aqqflwx.packetairdrop.claim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootLayoutTest {

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 9, LootLayout.SIZE})
    void everyItemHasItsOwnSlot(int items) {
        LootLayout layout = new LootLayout(items, 3, 42);

        assertEquals(items, layout.cells().size());
        assertEquals(IntStream.range(0, items).boxed().collect(Collectors.toSet()),
                layout.cells().values().stream().map(LootLayout.Cell::lootIndex).collect(Collectors.toSet()));
        assertTrue(layout.cells().keySet().stream().allMatch(slot -> slot >= 0 && slot < LootLayout.SIZE));
        assertTrue(layout.cells().values().stream().allMatch(cell -> cell.icon() >= 0 && cell.icon() < 3));
    }

    @Test
    void slotsAndIconsDifferBetweenAirdrops() {
        Set<Integer> slots = new HashSet<>();
        Set<Integer> icons = new HashSet<>();
        for (long seed = 0; seed < 1000; seed++) {
            new LootLayout(1, 3, seed).cells().forEach((slot, cell) -> {
                slots.add(slot);
                icons.add(cell.icon());
            });
        }

        assertEquals(LootLayout.SIZE, slots.size());
        assertEquals(3, icons.size());
    }

    @Test
    void emptySlotHidesNothing() {
        LootLayout layout = new LootLayout(1, 3, 42);

        assertEquals(LootLayout.SIZE - 1,
                IntStream.range(0, LootLayout.SIZE).filter(slot -> layout.lootIndexAt(slot).isEmpty()).count());
        assertTrue(layout.lootIndexAt(-999).isEmpty());
    }

    @Test
    void rejectsMoreItemsThanSlots() {
        assertThrows(IllegalArgumentException.class, () -> new LootLayout(LootLayout.SIZE + 1, 3, 42));
    }
}
