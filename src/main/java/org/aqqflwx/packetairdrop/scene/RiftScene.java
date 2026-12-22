package org.aqqflwx.packetairdrop.scene;

import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole show as a pure function of phase and tick. It keeps no state, so a viewer who comes late gets the same
 * picture as everyone else. All pieces share one anchor: the middle of the block the capsule lands on, at its bottom.
 */
public final class RiftScene {

    static final int VANISH_TICK = 32;

    private final PhaseDurations durations;
    private final float riftHeight;
    private final Capsule capsule;
    private final Shards shards;
    private final Beam beam;
    private final RiftDisc disc;
    private final LootOrbit loot;
    private final GroundWave ground;
    private final GroundCircle circle = new GroundCircle();
    private final Flower flower = new Flower();

    /** @param items how many items to show; only the first {@link LootOrbit#MAX_ITEMS} fit */
    public RiftScene(@NotNull PhaseDurations durations, int riftHeight, int items, @NotNull Rarity bestRarity,
                     @NotNull List<GroundBlock> groundBlocks) {
        this.durations = durations;
        this.riftHeight = riftHeight;
        capsule = new Capsule(riftHeight);
        shards = new Shards(capsule, riftHeight, durations.ticks(AirdropPhase.SEALED));
        beam = new Beam(riftHeight, bestRarity, durations.ticks(AirdropPhase.ANNOUNCED));
        disc = new RiftDisc(riftHeight);
        loot = new LootOrbit(Math.min(items, LootOrbit.MAX_ITEMS));
        ground = new GroundWave(List.copyOf(groundBlocks));
    }

    public @NotNull @Unmodifiable List<Piece> at(@NotNull AirdropPhase phase, int tick) {
        Moment moment = new Moment(phase, tick, durations.ticks(phase), turningTicks(phase, tick));
        List<Piece> pieces = new ArrayList<>();
        circle.addTo(pieces, moment);
        beam.addTo(pieces, moment);
        disc.addTo(pieces, moment);
        shards.addTo(pieces, moment);
        capsule.addTo(pieces, moment);
        ground.addTo(pieces, moment);
        flower.addTo(pieces, moment);
        loot.addTo(pieces, moment);
        return List.copyOf(pieces);
    }

    public @NotNull @Unmodifiable List<Cue> cuesAt(@NotNull AirdropPhase phase, int tick) {
        List<Cue> cues = new ArrayList<>();
        switch (phase) {
            case ANNOUNCED -> {
                if (tick == 0) {
                    cues.add(Cue.at(Cue.Type.MARK_APPEARS, 0, 1));
                }
                if (beam.isBeat(tick)) {
                    cues.add(Cue.at(Cue.Type.MARK_BEATS, 0, (float) tick / durations.ticks(phase)));
                }
            }
            case RIFT -> {
                if (tick == 4) {
                    cues.add(Cue.at(Cue.Type.RIFT_OPENS, riftHeight, 1));
                }
                if (tick > 4 && tick % 5 == 0) {
                    cues.add(Cue.at(Cue.Type.RIFT_BREATHES, riftHeight, 1));
                }
            }
            case FALLING -> {
                if (tick == Capsule.COCOON_CLOSED_TICK - 2) {
                    cues.add(Cue.at(Cue.Type.COCOON_CLOSES, riftHeight, 1));
                }
                if (tick == Capsule.COCOON_CLOSED_TICK + 8) {
                    cues.add(Cue.at(Cue.Type.FALL_BEGINS, capsule.height(phase, tick), 1));
                }
                if (tick > Capsule.COCOON_CLOSED_TICK && tick % 2 == 0) {
                    cues.add(Cue.at(Cue.Type.FALLS, capsule.height(phase, tick), 1));
                }
            }
            case HOVER -> {
                if (tick == 0) {
                    cues.add(Cue.at(Cue.Type.FREEZES, 0, 1));
                }
            }
            case IMPACT -> {
                if (tick == Capsule.HIT_TICK) {
                    cues.add(Cue.at(Cue.Type.HITS, 0, 1));
                }
                if (tick == Shards.SPREAD_TICK) {
                    cues.add(Cue.at(Cue.Type.SHARDS_SPREAD, 1, 1));
                }
            }
            case SEALED -> addSealedCues(cues, tick);
            case BLOOM -> {
                if (tick == Capsule.SHELL_BREAKS_TICK) {
                    cues.add(Cue.at(Cue.Type.SHELL_BREAKS, Capsule.RESTING_HEIGHT, 1));
                }
                if (tick == Beam.LOOT_BEAM_TICK) {
                    cues.add(Cue.at(Cue.Type.BEAM_SHOOTS, 1, 1));
                }
                addLanding(cues, Shards.COUNT - 1, tick, turningTicks(phase, tick), 0);
            }
            case OPEN -> {
                if (tick == 0) {
                    cues.add(Cue.at(Cue.Type.LOOT_OPENS, 1.5f, 1));
                }
                if (tick % 20 == 0) {
                    cues.add(Cue.at(Cue.Type.LOOT_SPARKLES, 1.8f, 1));
                }
            }
            case COLLAPSE -> {
                if (tick == 0) {
                    cues.add(Cue.at(Cue.Type.COLLAPSES, 1.1f, 1));
                }
                if (tick == VANISH_TICK - 2) {
                    cues.add(Cue.at(Cue.Type.VANISHES, 1.1f, 1));
                }
            }
            default -> {
            }
        }
        return List.copyOf(cues);
    }

    private void addSealedCues(List<Cue> cues, int tick) {
        if (tick % Capsule.HEARTBEAT_PERIOD == 0) {
            cues.add(Cue.at(Cue.Type.HEART_BEATS, Capsule.RESTING_HEIGHT,
                    (float) tick / durations.ticks(AirdropPhase.SEALED)));
        }
        for (int shard = 0; shard < Shards.COUNT; shard++) {
            int dropTick = shards.dropTick(shard);
            if (tick == dropTick - Shards.DIM_TICKS) {
                cues.add(new Cue(Cue.Type.SHARD_DIMS, shardOffset(shard, turningTicks(AirdropPhase.SEALED, tick), 1), 1));
            }
            addLanding(cues, shard, tick, turningTicks(AirdropPhase.SEALED, tick), dropTick);
        }
    }

    private static void addLanding(List<Cue> cues, int shard, int tick, int turning, int dropTick) {
        if (tick == dropTick + Shards.DROP_TICKS - 1) {
            cues.add(new Cue(Cue.Type.SHARD_LANDS, shardOffset(shard, turning, 0.1f), 1));
        }
    }

    /** Positive yaw turns the X axis of an entity towards Z. */
    private static Vector3f shardOffset(int shard, int turning, float height) {
        double yaw = Math.toRadians(Shards.yaw(shard) + Moment.SPIN * turning);
        return new Vector3f((float) Math.cos(yaw) * Shards.ORBIT_RADIUS, height,
                (float) Math.sin(yaw) * Shards.ORBIT_RADIUS);
    }

    private int turningTicks(AirdropPhase phase, int tick) {
        int ticks = phase == AirdropPhase.HOVER ? 0 : tick;
        for (AirdropPhase past = AirdropPhase.ANNOUNCED; past != phase; past = past.next()) {
            if (past != AirdropPhase.HOVER) {
                ticks += durations.ticks(past);
            }
        }
        return ticks;
    }
}
