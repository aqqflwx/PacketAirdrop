package org.aqqflwx.packetairdrop.claim;

import org.aqqflwx.packetairdrop.event.Airdrop;
import org.jetbrains.annotations.NotNull;

@FunctionalInterface
public interface ClaimListener {

    /** Called on the main thread when the receiver already has the item. */
    void onClaim(@NotNull Airdrop airdrop, int lootIndex, @NotNull Receiver receiver);
}
