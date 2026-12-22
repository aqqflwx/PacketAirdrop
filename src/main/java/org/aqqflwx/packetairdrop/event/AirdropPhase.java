package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

/** Stages of an airdrop, in the order they are played. */
public enum AirdropPhase {
    ANNOUNCED,
    RIFT,
    FALLING,
    HOVER,
    IMPACT,
    SEALED,
    BLOOM,
    OPEN,
    COLLAPSE,
    FINISHED,
    ABORTED;

    /** Whether the airdrop is over. */
    public boolean isFinal() {
        return this == FINISHED || this == ABORTED;
    }

    /** @throws IllegalStateException if this phase is final */
    public @NotNull AirdropPhase next() {
        if (isFinal()) {
            throw new IllegalStateException(this + " is final");
        }
        return values()[ordinal() + 1];
    }
}
