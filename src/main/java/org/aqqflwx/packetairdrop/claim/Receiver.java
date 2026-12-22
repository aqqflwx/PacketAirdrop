package org.aqqflwx.packetairdrop.claim;

import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** The one who gets the loot. An interface, so that the rules of {@link ClaimService} are tested without a server. */
public interface Receiver {

    @NotNull UUID id();

    @NotNull String name();

    boolean canReach(@NotNull AirdropPosition position);

    /**
     * Whether the inventory has an empty slot, which is enough for any loot. Deliberately knows nothing about the item:
     * otherwise a player with a full inventory could find out what is hidden by watching which clicks are refused.
     */
    boolean hasEmptySlot();

    void give(@NotNull RolledLoot loot);
}
