package org.aqqflwx.packetairdrop.scene;

import org.aqqflwx.packetairdrop.loot.Rarity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Easing.lerp;
import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/** A thin bright column inside coloured glass. It beats before the rift opens and shows the best rarity afterwards. */
final class Beam {

    private static final int BEAM_INDEX = 2;
    private static final int GLOW_INDEX = 3;
    private static final Quaternionf STRAIGHT = new Quaternionf();

    private static final int FIRST_BEAT = 44;
    static final int LOOT_BEAM_TICK = 12;
    private static final float LOOT_BEAM_BOTTOM = 1.1f;

    private final float riftHeight;
    private final PieceKind lootGlow;
    private final List<Integer> beats;

    Beam(float riftHeight, Rarity bestRarity, int announceTicks) {
        this.riftHeight = riftHeight;
        this.lootGlow = switch (bestRarity) {
            case COMMON -> PieceKind.BEAM_COMMON;
            case RARE -> PieceKind.BEAM_RARE;
            case LEGENDARY -> PieceKind.BEAM_LEGENDARY;
        };
        this.beats = beats(announceTicks);
    }

    /** Once every three seconds at first, almost twice a second at the end. Multiples of 4 to match keyframes. */
    private static List<Integer> beats(int announceTicks) {
        List<Integer> beats = new ArrayList<>();
        int tick = FIRST_BEAT;
        while (tick < announceTicks) {
            beats.add(tick);
            tick += 12 + 4 * Math.round(12 * (1 - (float) tick / announceTicks));
        }
        return List.copyOf(beats);
    }

    boolean isBeat(int tick) {
        return beats.contains(tick);
    }

    void addTo(List<Piece> pieces, Moment moment) {
        switch (moment.phase()) {
            case ANNOUNCED -> {
                add(pieces, moment, PieceKind.BEAM_GLOW, 4, tick -> new Shape(0,
                        riftHeight * Easing.out(progress(tick, 4, 40)), 0.14f, 0.4f + 0.7f * beatStrength(tick)));
            }
            case RIFT -> {
                if (moment.tick() < 50) {
                    // Drawn up into the rift
                    add(pieces, moment, PieceKind.BEAM_GLOW, 4, tick -> {
                        float gone = progress(tick, 20, 30);
                        return new Shape(riftHeight * Easing.in(gone), riftHeight,
                                lerp(0.14f, 0.02f, gone), lerp(0.4f, 0.05f, gone));
                    });
                }
            }
            case BLOOM -> {
                if (moment.tick() >= LOOT_BEAM_TICK) {
                    add(pieces, moment, lootGlow, 4, tick -> {
                        float shot = progress(tick, LOOT_BEAM_TICK, 12);
                        return new Shape(LOOT_BEAM_BOTTOM, LOOT_BEAM_BOTTOM + riftHeight * 1.4f * Easing.out(shot), 0.16f,
                                lerp(1.6f, 0.5f, Easing.inOut(progress(tick, LOOT_BEAM_TICK + 4, 20))));
                    });
                }
            }
            case OPEN -> add(pieces, moment, lootGlow, 40, tick -> lootBeam(1));
            case COLLAPSE -> {
                if (moment.tick() < 20) {
                    add(pieces, moment, lootGlow, 4, tick -> lootBeam(1 - progress(tick, 0, 20)));
                }
            }
            default -> {
            }
        }
    }

    private Shape lootBeam(float width) {
        return new Shape(LOOT_BEAM_BOTTOM, LOOT_BEAM_BOTTOM + riftHeight * 1.4f, 0.16f * width, 0.5f * width);
    }

    private float beatStrength(float tick) {
        float strength = 0;
        for (int beat : beats) {
            strength = Math.max(strength, Easing.beat(tick - beat));
        }
        return strength;
    }

    private record Shape(float bottom, float top, float width, float glowWidth) {

        Transform column(float width) {
            return Transform.standing(new Vector3f(0, bottom, 0),
                    new Vector3f(Math.max(0.01f, width), Math.max(0.01f, top - bottom), Math.max(0.01f, width)), STRAIGHT);
        }
    }

    private interface ShapeCurve {
        Shape at(float tick);
    }

    private static void add(List<Piece> pieces, Moment moment, PieceKind glow, int step, ShapeCurve curve) {
        pieces.add(moment.moving(BEAM_INDEX, PieceKind.BEAM, 0, 0, step, 0,
                tick -> curve.at(tick).column(curve.at(tick).width())));
        pieces.add(moment.moving(GLOW_INDEX, glow, 0, 0, step, 0,
                tick -> curve.at(tick).column(curve.at(tick).glowWidth())));
    }
}
