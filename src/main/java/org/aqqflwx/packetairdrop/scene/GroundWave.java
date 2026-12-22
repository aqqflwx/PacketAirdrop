package org.aqqflwx.packetairdrop.scene;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

import static org.aqqflwx.packetairdrop.scene.Moment.progress;

/**
 * Copies of the real blocks that jump one after another, from the middle outwards. They appear shortly before the impact,
 * hidden inside the real blocks: slightly smaller, so that their faces do not flicker.
 */
@RequiredArgsConstructor
public final class GroundWave {

    public static final int FIRST_INDEX = 200;
    /** Everything within this distance except the middle block: 36 blocks. */
    public static final int RADIUS_SQUARED = 10;

    /** Tick of {@code FALLING}. */
    static final int APPEAR_TICK = 50;
    private static final float RESTING_SCALE = 0.98f;
    private static final int JUMP_TICKS = 13;

    private final List<GroundBlock> blocks;

    void addTo(List<Piece> pieces, Moment moment) {
        boolean waiting = moment.phase() == AirdropPhase.FALLING && moment.tick() >= APPEAR_TICK;
        if (!waiting && moment.phase() != AirdropPhase.IMPACT) {
            return;
        }
        for (int i = 0; i < blocks.size(); i++) {
            GroundBlock block = blocks.get(i);
            int index = FIRST_INDEX + i;
            pieces.add(waiting
                    ? moment.still(index, PieceKind.GROUND, 0, 0, jump(block, 0))
                    : moment.moving(index, PieceKind.GROUND, 0, 0, 3, 0, tick -> jump(block, tick)));
        }
    }

    private static Transform jump(GroundBlock block, float tick) {
        float distance = (float) Math.sqrt(block.x() * block.x() + block.z() * block.z());
        float p = progress(tick, (distance - 1) * 3, JUMP_TICKS);
        float height = (1.9f - distance * 0.35f) * 4 * p * (1 - p);
        Quaternionf tilt = new Quaternionf();
        if (height > 0) {
            // Around the horizontal axis across the direction from the middle, so the block leans outwards
            tilt.rotateAxis((float) (Math.toRadians(28) * Math.sin(Math.PI * p)),
                    block.z() / distance, 0, -block.x() / distance);
        }
        return Transform.centered(new Vector3f(block.x(), block.y() + 0.5f + height, block.z()),
                new Vector3f(RESTING_SCALE), tilt);
    }
}
