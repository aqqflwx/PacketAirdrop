package org.aqqflwx.packetairdrop.render;

import com.github.retrooper.packetevents.protocol.player.User;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

record Viewer(@NotNull Player player, @NotNull User user) {
}
