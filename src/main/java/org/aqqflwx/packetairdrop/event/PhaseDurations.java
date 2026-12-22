package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

/** The only source of phase lengths, both configurable and fixed. */
public record PhaseDurations(int announceTicks, int sealedTicks, int openTicks) {

    private static final int TICKS_PER_SECOND = 20;

    public PhaseDurations {
        if (announceTicks < 1 || sealedTicks < 1 || openTicks < 1) {
            throw new IllegalArgumentException("Phase durations must be positive");
        }
    }

    public static @NotNull PhaseDurations ofSeconds(int announce, int sealed, int open) {
        return new PhaseDurations(
                announce * TICKS_PER_SECOND,
                sealed * TICKS_PER_SECOND,
                open * TICKS_PER_SECOND);
    }

    /** @throws IllegalArgumentException for {@code FINISHED} and {@code ABORTED}, which do not last */
    public int ticks(@NotNull AirdropPhase phase) {
        return switch (phase) {
            case ANNOUNCED -> announceTicks;
            case RIFT, FALLING -> 60;
            case HOVER -> 20;
            case IMPACT -> 30;
            case SEALED -> sealedTicks;
            case BLOOM, COLLAPSE -> 40;
            case OPEN -> openTicks;
            case FINISHED, ABORTED -> throw new IllegalArgumentException(phase + " has no duration");
        };
    }
}
