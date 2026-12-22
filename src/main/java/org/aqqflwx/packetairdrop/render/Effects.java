package org.aqqflwx.packetairdrop.render;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.scene.Cue;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/** Turns cues of the scene into sounds and particles. Only viewers get them. */
@RequiredArgsConstructor
final class Effects {

    private static final SoundCategory CATEGORY = SoundCategory.AMBIENT;
    /** A sound is heard at 16 blocks per unit of volume: these reach 96, 48 and 24 blocks. */
    private static final float FAR = 6;
    private static final float MIDDLE = 3;
    private static final float NEAR = 1.5f;

    private static final Particle.DustTransition VIOLET_DUST =
            new Particle.DustTransition(Color.fromRGB(0xE9C8FF), Color.fromRGB(0x5A1E96), 1.6f);

    private final Location anchor;
    private final BlockData shard;
    private final Rarity bestRarity;

    private Collection<Viewer> viewers;
    private int packets;

    /** Returns how many packets each viewer has received. */
    int play(@NotNull Cue cue, @NotNull BlockData groundBlock, @NotNull Collection<Viewer> receivers) {
        viewers = receivers;
        packets = 0;
        Location place = anchor.clone().add(cue.offset().x(), cue.offset().y(), cue.offset().z());
        switch (cue.type()) {
            case MARK_APPEARS -> {
                sound(place, Sound.BLOCK_BEACON_ACTIVATE, FAR, 0.5f);
                sound(place, Sound.BLOCK_END_PORTAL_FRAME_FILL, MIDDLE, 0.5f);
                particles(Particle.REVERSE_PORTAL, place, 80, 2.5, 0.1, 0.05, null);
            }
            case MARK_BEATS -> {
                sound(place, Sound.ENTITY_WARDEN_HEARTBEAT, FAR, 0.6f + 0.7f * cue.strength());
                particles(Particle.END_ROD, place, 6 + (int) (14 * cue.strength()), 1.8, 0.1, 0.03, null);
            }
            case RIFT_OPENS -> {
                sound(place, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, FAR * 2, 0.5f);
                sound(place, Sound.BLOCK_END_PORTAL_SPAWN, FAR, 0.6f);
                particles(Particle.REVERSE_PORTAL, place, 300, 1, 0.5, 0.6, null);
            }
            case RIFT_BREATHES -> particles(Particle.DUST_COLOR_TRANSITION, place, 35, 4, 0.6, 0, VIOLET_DUST);
            case COCOON_CLOSES -> {
                sound(place, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, FAR * 2, 0.5f);
                particles(Particle.END_ROD, place, 60, 0.5, 0.5, 0.25, null);
            }
            case FALL_BEGINS -> sound(place, Sound.ITEM_TRIDENT_RIPTIDE_3, FAR * 2, 0.5f);
            case FALLS -> particles(Particle.DUST_COLOR_TRANSITION, place.add(0, 2, 0), 14, 0.35, 1.2, 0, VIOLET_DUST);
            case HITS -> {
                sound(place, Sound.ENTITY_GENERIC_EXPLODE, FAR, 0.5f);
                sound(place, Sound.ENTITY_WITHER_BREAK_BLOCK, FAR, 0.5f);
                sound(place, Sound.BLOCK_ANVIL_LAND, MIDDLE, 0.5f);
                particles(Particle.EXPLOSION_EMITTER, place, 1, 0, 0, 0, null);
                particles(Particle.BLOCK, place.add(0, 0.3, 0), 220, 2, 0.3, 0.3, groundBlock);
                particles(Particle.CAMPFIRE_COSY_SMOKE, place, 35, 2.2, 0.1, 0.02, null);
            }
            case SHARDS_SPREAD -> {
                sound(place, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, MIDDLE, 0.5f);
                sound(place, Sound.BLOCK_BEACON_POWER_SELECT, MIDDLE, 0.6f);
                particles(Particle.END_ROD, place, 40, 0.3, 0.3, 0.15, null);
            }
            case HEART_BEATS -> sound(place, Sound.ENTITY_WARDEN_HEARTBEAT, NEAR, 0.8f + 0.4f * cue.strength());
            case SHARD_DIMS -> sound(place, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, NEAR, 0.6f);
            case SHARD_LANDS -> {
                sound(place, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, MIDDLE, 0.7f);
                particles(Particle.BLOCK, place, 25, 0.15, 0.1, 0.1, shard);
            }
            case SHELL_BREAKS -> {
                sound(place, Sound.BLOCK_GLASS_BREAK, MIDDLE, 0.6f);
                sound(place, Sound.BLOCK_AMETHYST_BLOCK_BREAK, MIDDLE, 0.6f);
                particles(Particle.BLOCK, place, 60, 0.4, 0.4, 0.2, Material.PURPLE_STAINED_GLASS.createBlockData());
                particles(Particle.END_ROD, place, 50, 0.2, 0.2, 0.2, null);
            }
            case BEAM_SHOOTS -> {
                sound(place, Sound.BLOCK_BEACON_POWER_SELECT, FAR, 1.2f);
                if (bestRarity == Rarity.LEGENDARY) {
                    sound(place, Sound.UI_TOAST_CHALLENGE_COMPLETE, FAR, 0.9f);
                    particles(Particle.TOTEM_OF_UNDYING, place, 90, 0.3, 0.5, 0.5, null);
                }
            }
            case LOOT_OPENS -> sound(place, Sound.BLOCK_AMETHYST_BLOCK_CHIME, MIDDLE, 1);
            case LOOT_SPARKLES -> particles(Particle.END_ROD, place, 4, 0.9, 0.5, 0.01, null);
            case LOOT_TAKEN -> {
                sound(place, Sound.BLOCK_AMETHYST_BLOCK_HIT, NEAR, 1.4f);
                particles(Particle.END_ROD, place, 14, 0.1, 0.1, 0.08, null);
            }
            case COLLAPSES -> {
                sound(place, Sound.BLOCK_BEACON_DEACTIVATE, FAR, 0.7f);
                particles(Particle.PORTAL, place, 150, 0.2, 0.2, 1.8, null);
            }
            case VANISHES -> {
                sound(place, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, MIDDLE, 0.6f);
                particles(Particle.END_ROD, place, 90, 0.05, 0.05, 0.35, null);
                particles(Particle.EXPLOSION, place, 1, 0, 0, 0, null);
            }
        }
        return packets;
    }

    private void sound(Location place, Sound sound, float volume, float pitch) {
        packets++;
        for (Viewer viewer : viewers) {
            viewer.player().playSound(place, sound, CATEGORY, volume, pitch);
        }
    }

    /** Forced, or the client would not show particles further than 32 blocks. */
    private <T> void particles(Particle particle, Location place, int count, double spread, double spreadY,
                               double speed, T data) {
        packets++;
        for (Viewer viewer : viewers) {
            Player player = viewer.player();
            player.spawnParticle(particle, place, count, spread, spreadY, spread, speed, data, true);
        }
    }
}
