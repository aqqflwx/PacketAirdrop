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

    /** Whether the whole stack fits into the inventory. */
    boolean hasSpaceFor(@NotNull RolledLoot loot);

    void give(@NotNull RolledLoot loot);
}
