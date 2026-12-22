package org.aqqflwx.packetairdrop.history;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.claim.ClaimListener;
import org.aqqflwx.packetairdrop.claim.Receiver;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.aqqflwx.packetairdrop.storage.AirdropRecord;
import org.aqqflwx.packetairdrop.storage.ClaimRecord;
import org.aqqflwx.packetairdrop.storage.Storage;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Translates what happens in the game into database records. The storage itself knows nothing about airdrops. */
@RequiredArgsConstructor
public final class AirdropHistory implements AirdropListener, ClaimListener {

    private final Storage storage;

    private UUID started;

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        if (phase == AirdropPhase.ANNOUNCED && !airdrop.getId().equals(started)) {
            // The debug command may play this phase again
            started = airdrop.getId();
            AirdropPosition position = airdrop.getPosition();
            storage.airdropStarted(new AirdropRecord(airdrop.getId(), position.world(),
                    position.x(), position.y(), position.z(), System.currentTimeMillis()));
        } else if (phase.isFinal() && airdrop.getId().equals(started)) {
            storage.airdropEnded(airdrop.getId(), phase == AirdropPhase.ABORTED, System.currentTimeMillis());
        }
    }

    @Override
    public void onClaim(@NotNull Airdrop airdrop, int lootIndex, @NotNull Receiver receiver) {
        RolledLoot loot = airdrop.getLoot().get(lootIndex);
        Rarity rarity = loot.entry().rarity();
        storage.claimed(new ClaimRecord(airdrop.getId(), lootIndex, receiver.id(), receiver.name(),
                loot.entry().item().toString(), loot.amount(), rarity.name(), rarity == Rarity.LEGENDARY,
                System.currentTimeMillis()));
    }
}
