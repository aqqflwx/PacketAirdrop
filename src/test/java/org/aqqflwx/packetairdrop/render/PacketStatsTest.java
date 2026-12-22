package org.aqqflwx.packetairdrop.render;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PacketStatsTest {

    private final PacketStats stats = new PacketStats();

    @Test
    void reportsAverageAndPeakPerViewer() {
        stats.sent(100);

        assertEquals(Optional.of("Scene packets per viewer: 10.0/s on average, 50 in the busiest second, viewers: 2"),
                play(2));
        assertEquals(Optional.of("Scene packets per viewer: 0.0/s on average, 0 in the busiest second, viewers: 2"),
                play(2));
    }

    @Test
    void saysWhenNobodyIsWatching() {
        assertEquals(Optional.of("Scene has no viewers"), play(0));
    }

    private Optional<String> play(int viewers) {
        for (int tick = 1; tick < 100; tick++) {
            assertEquals(Optional.empty(), stats.tick(viewers));
        }
        return stats.tick(viewers);
    }
}
