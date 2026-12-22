package org.aqqflwx.packetairdrop.render;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * @param viewDistance blocks from the capsule at which the scene appears
 * @param height       blocks from the ground to the rift
 */
public record VisualSettings(int viewDistance, int height, boolean groundWave, @NotNull NamespacedKey shardBlock) {
}
