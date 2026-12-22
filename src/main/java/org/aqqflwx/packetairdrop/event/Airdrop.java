package org.aqqflwx.packetairdrop.event;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.BitSet;
import java.util.List;
import java.util.UUID;

/** A single airdrop. Everyone can read it, only {@link AirdropService} can change it. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class Airdrop {

    @Getter
    private final @NotNull UUID id;
    @Getter
    private final long seed;
    @Getter
    private final @NotNull AirdropPosition position;
    @Getter
    private final @NotNull PhaseDurations durations;
    @Getter
    private final @NotNull @Unmodifiable List<RolledLoot> loot;

    /** Indexes in {@link #loot}. */
    private final BitSet taken = new BitSet();

    @Getter
    private @NotNull AirdropPhase phase = AirdropPhase.ANNOUNCED;
    /** Ticks since the current phase began. */
    @Getter
    private int phaseTick;

    /**
     * Ticks left until the given phase begins.
     *
     * @throws IllegalArgumentException if the phase has already begun or is never reached in normal play
     */
    public int ticksUntil(@NotNull AirdropPhase target) {
        if (target.compareTo(phase) <= 0 || target == AirdropPhase.ABORTED) {
            throw new IllegalArgumentException(target + " does not come after " + phase);
        }
        int ticks = durations.ticks(phase) - phaseTick;
        for (AirdropPhase between = phase.next(); between != target; between = between.next()) {
            ticks += durations.ticks(between);
        }
        return ticks;
    }

    public boolean isTaken(int lootIndex) {
        return taken.get(lootIndex);
    }

    /** Returns false if there is no such item or somebody already has it. */
    boolean take(int lootIndex) {
        if (lootIndex < 0 || lootIndex >= loot.size() || taken.get(lootIndex)) {
            return false;
        }
        taken.set(lootIndex);
        return true;
    }

    void enter(AirdropPhase phase) {
        this.phase = phase;
        phaseTick = 0;
    }

    /** Returns true once the current phase is over: its time is up, or all loot is taken. */
    boolean tick() {
        phaseTick++;
        boolean emptied = phase == AirdropPhase.OPEN && taken.cardinality() == loot.size();
        return emptied || phaseTick >= durations.ticks(phase);
    }
}
