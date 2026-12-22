package org.aqqflwx.packetairdrop.claim;

import org.aqqflwx.packetairdrop.loot.LootTable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Random;

/** Scatters loot over the menu. Neither the slot nor the icon depends on what is hidden there. */
final class LootLayout {

    static final int SIZE = LootTable.MAX_ROLLS;

    /** @param icon number of the icon that hides the item */
    record Cell(int lootIndex, int icon) {
    }

    private final Map<Integer, Cell> cells = new HashMap<>();

    LootLayout(int items, int icons, long seed) {
        if (items > SIZE) {
            throw new IllegalArgumentException(items + " items do not fit into " + SIZE + " slots");
        }
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < SIZE; slot++) {
            slots.add(slot);
        }
        Random random = new Random(seed);
        Collections.shuffle(slots, random);
        for (int item = 0; item < items; item++) {
            cells.put(slots.get(item), new Cell(item, random.nextInt(icons)));
        }
    }

    @NotNull Map<Integer, Cell> cells() {
        return Collections.unmodifiableMap(cells);
    }

    @NotNull OptionalInt lootIndexAt(int slot) {
        Cell cell = cells.get(slot);
        return cell == null ? OptionalInt.empty() : OptionalInt.of(cell.lootIndex());
    }
}
