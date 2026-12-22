package org.aqqflwx.packetairdrop.render;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Optional;

/** Counts scene packets and reports them every five seconds. */
final class PacketStats {

    private static final int TICKS_PER_SECOND = 20;
    private static final int REPORT_SECONDS = 5;

    private int ticks;
    private int sentThisSecond;
    private double total;
    private double busiest;

    void sent(int packets) {
        sentThisSecond += packets;
    }

    /** Must be called every tick. Returns a report when it is time for one. */
    @NotNull Optional<String> tick(int viewers) {
        ticks++;
        if (ticks % TICKS_PER_SECOND == 0) {
            double perViewer = viewers == 0 ? 0 : (double) sentThisSecond / viewers;
            total += perViewer;
            busiest = Math.max(busiest, perViewer);
            sentThisSecond = 0;
        }
        if (ticks < TICKS_PER_SECOND * REPORT_SECONDS) {
            return Optional.empty();
        }
        String report = viewers == 0
                ? "Scene has no viewers"
                : String.format(Locale.ROOT, "Scene packets per viewer: %.1f/s on average, %.0f in the busiest second,"
                        + " viewers: %d", total / REPORT_SECONDS, busiest, viewers);
        ticks = 0;
        total = 0;
        busiest = 0;
        return Optional.of(report);
    }
}
