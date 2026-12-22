package org.aqqflwx.packetairdrop.claim;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The only way loot leaves the capsule. Main thread only, so two players can never be here at once.
 * The item is removed from the airdrop before it is given: a failure in between loses it, but never doubles it.
 */
@RequiredArgsConstructor
public final class ClaimService {

    private final AirdropService airdrops;
    private final ClaimCooldown cooldown;
    private final ClaimListener listener;
    private final Logger logger;

    /** @param airdropId the airdrop the player is looking at, which may already be replaced by another one */
    public @NotNull ClaimResult claim(@NotNull Receiver receiver, @NotNull UUID airdropId, int lootIndex) {
        Airdrop airdrop = airdrops.getCurrent();
        if (airdrop == null || !airdrop.getId().equals(airdropId) || airdrop.getPhase() != AirdropPhase.OPEN) {
            return ClaimResult.CLOSED;
        }
        if (airdrop.isTaken(lootIndex)) {
            return ClaimResult.TAKEN;
        }
        if (!receiver.canReach(airdrop.getPosition())) {
            return ClaimResult.TOO_FAR;
        }
        if (cooldown.isActive(receiver.id())) {
            return ClaimResult.TOO_FAST;
        }
        RolledLoot loot = airdrop.getLoot().get(lootIndex);
        if (!receiver.hasSpaceFor(loot)) {
            return ClaimResult.NO_SPACE;
        }
        if (!airdrops.take(lootIndex)) {
            return ClaimResult.TAKEN;
        }
        cooldown.start(receiver.id());
        try {
            receiver.give(loot);
        } catch (RuntimeException e) {
            logger.log(Level.SEVERE, "Failed to give " + loot.entry().item() + " x" + loot.amount() + " to "
                    + receiver.name() + ", the item is lost", e);
            return ClaimResult.CLOSED;
        }
        try {
            listener.onClaim(airdrop, lootIndex, receiver);
        } catch (RuntimeException e) {
            logger.log(Level.SEVERE, "Claim listener failed", e);
        }
        return ClaimResult.CLAIMED;
    }
}
