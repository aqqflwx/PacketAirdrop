package org.aqqflwx.packetairdrop.claim;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;

/** Keeps one player from emptying the capsule in a moment. */
@RequiredArgsConstructor
public final class ClaimCooldown {

    /** Half a second. */
    public static final int TICKS = 10;

    private final IntSupplier currentTick;
    private final Map<UUID, Integer> lastClaims = new HashMap<>();

    boolean isActive(@NotNull UUID player) {
        int now = currentTick.getAsInt();
        lastClaims.values().removeIf(tick -> now - tick >= TICKS);
        return lastClaims.containsKey(player);
    }

    void start(@NotNull UUID player) {
        lastClaims.put(player, currentTick.getAsInt());
    }
}
