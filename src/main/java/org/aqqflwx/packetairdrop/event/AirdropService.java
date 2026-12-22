package org.aqqflwx.packetairdrop.event;

import org.aqqflwx.packetairdrop.loot.LootRoller;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Runs at most one airdrop and is the only place where its phase changes. Main thread only. */
public final class AirdropService {

    private final List<AirdropListener> listeners;
    private final Logger logger;

    private Airdrop current;

    public AirdropService(@NotNull List<AirdropListener> listeners, @NotNull Logger logger) {
        this.listeners = new ArrayList<>(listeners);
        this.logger = logger;
    }

    /** For listeners that need this service themselves. */
    public void addListener(@NotNull AirdropListener listener) {
        listeners.add(listener);
    }

    /** The airdrop keeps the given durations and loot until it ends, whatever happens to the config. */
    public @NotNull StartResult start(@NotNull AirdropPosition position, @NotNull PhaseDurations durations,
                                      @NotNull LootTable lootTable, long seed) {
        if (current != null) {
            return StartResult.ALREADY_RUNNING;
        }
        if (lootTable.isEmpty()) {
            return StartResult.NO_LOOT;
        }
        current = new Airdrop(UUID.randomUUID(), seed, position, durations,
                LootRoller.roll(lootTable, new Random(seed)));
        enter(current, AirdropPhase.ANNOUNCED);
        return StartResult.STARTED;
    }

    /** Aborts the airdrop right away. Returns false if there was nothing to abort. */
    public boolean stop() {
        if (current == null || current.getPhase().isFinal()) {
            return false;
        }
        enter(current, AirdropPhase.ABORTED);
        return true;
    }

    /** Starts the given phase of the current airdrop right away, even if it has already been played. */
    @ApiStatus.Internal
    public void jumpTo(@NotNull AirdropPhase phase) {
        if (current == null || current.getPhase().isFinal() || phase.isFinal()) {
            throw new IllegalStateException("Cannot jump to " + phase);
        }
        enter(current, phase);
    }

    /**
     * Removes the item from the airdrop for good. Only {@code ClaimService} may call this.
     *
     * @return false if the airdrop is not open or the item is gone, and then nothing must be given to the player
     */
    public boolean take(int lootIndex) {
        return current != null && current.getPhase() == AirdropPhase.OPEN && current.take(lootIndex);
    }

    public void tick() {
        if (current != null && current.tick()) {
            enter(current, current.getPhase().next());
        }
    }

    public @Nullable Airdrop getCurrent() {
        return current;
    }

    private void enter(Airdrop airdrop, AirdropPhase phase) {
        airdrop.enter(phase);
        try {
            notifyListeners(airdrop, phase);
        } finally {
            // Cleared last: a listener must not start a new airdrop before the others learn that this one is over
            if (phase.isFinal()) {
                current = null;
            }
        }
    }

    private void notifyListeners(Airdrop airdrop, AirdropPhase phase) {
        for (AirdropListener listener : listeners) {
            // The previous listener called stop(), and everyone has already been told about ABORTED
            if (airdrop.getPhase() != phase) {
                return;
            }
            try {
                listener.onPhaseChange(airdrop, phase);
            } catch (RuntimeException e) {
                logger.log(Level.SEVERE, "Airdrop listener failed on " + phase, e);
            }
        }
    }
}
