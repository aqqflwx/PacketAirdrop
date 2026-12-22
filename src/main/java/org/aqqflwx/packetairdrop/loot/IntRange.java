package org.aqqflwx.packetairdrop.loot;

import org.jetbrains.annotations.NotNull;

import java.util.random.RandomGenerator;

/** Inclusive range of positive integers. */
public record IntRange(int min, int max) {

    public IntRange {
        if (min < 1 || min > max) {
            throw new IllegalArgumentException("Invalid range " + min + "-" + max);
        }
    }

    public int pick(@NotNull RandomGenerator random) {
        return min + random.nextInt(max - min + 1);
    }
}
