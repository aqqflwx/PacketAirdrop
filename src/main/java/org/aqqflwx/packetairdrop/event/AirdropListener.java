package org.aqqflwx.packetairdrop.event;

import org.jetbrains.annotations.NotNull;

@FunctionalInterface
public interface AirdropListener {

    /**
     * Called on the main thread after the airdrop has entered the phase.
     * {@code ABORTED} may arrive while the plugin is being disabled, so it must be handled without scheduling tasks.
     * It may also be the first phase a listener sees, if another listener has stopped the airdrop earlier,
     * so handling it must not rely on any previous phase.
     */
    void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase);
}
