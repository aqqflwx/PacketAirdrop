package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

@FunctionalInterface
public interface AirdropListener {

    /**
     * Called on the main thread after the airdrop has entered the phase.
     * {@code ABORTED} may arrive while the plugin is being disabled, so it must be handled without scheduling tasks.
     */
    void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase);
}
