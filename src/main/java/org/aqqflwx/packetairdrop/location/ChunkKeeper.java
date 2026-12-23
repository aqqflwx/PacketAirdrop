package org.aqqflwx.packetairdrop.location;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropListener;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Keeps the landing place loaded until the end: reading blocks of an unloaded chunk would freeze the server. */
@RequiredArgsConstructor
public final class ChunkKeeper implements AirdropListener {

    private final Plugin plugin;

    private World world;

    @Override
    public void onPhaseChange(@NotNull Airdrop airdrop, @NotNull AirdropPhase phase) {
        if (phase.isFinal()) {
            if (world != null) {
                world.removePluginChunkTickets(plugin);
                world = null;
            }
        } else if (world == null) {
            AirdropPosition position = airdrop.getPosition();
            world = plugin.getServer().getWorld(position.world());
            if (world != null) {
                keep(position);
            }
        }
    }

    private void keep(AirdropPosition position) {
        int reach = LandingRule.REACH;
        for (int x = position.x() - reach >> 4; x <= position.x() + reach >> 4; x++) {
            for (int z = position.z() - reach >> 4; z <= position.z() + reach >> 4; z++) {
                world.addPluginChunkTicket(x, z, plugin);
            }
        }
    }
}
