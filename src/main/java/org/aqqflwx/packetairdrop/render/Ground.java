package org.aqqflwx.packetairdrop.render;

import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.scene.GroundBlock;
import org.aqqflwx.packetairdrop.scene.GroundWave;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Real blocks around the impact. The world is only read, never changed.
 *
 * @param middle the block right under the capsule, empty in the air
 */
record Ground(@NotNull @Unmodifiable List<GroundBlock> blocks, @NotNull @Unmodifiable List<Look> looks,
                     @NotNull Optional<BlockData> middle) {

    private static final int SEARCH_UP = 2;
    private static final int SEARCH_DOWN = 3;
    private static final int REACH = (int) Math.sqrt(GroundWave.RADIUS_SQUARED);

    static @NotNull Ground nothing() {
        return new Ground(List.of(), List.of(), Optional.empty());
    }

    static @NotNull Ground read(@NotNull World world, @NotNull AirdropPosition position) {
        List<GroundBlock> blocks = new ArrayList<>();
        List<Look> looks = new ArrayList<>();
        BlockData middle = null;
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                if (x * x + z * z > GroundWave.RADIUS_SQUARED) {
                    continue;
                }
                Block surface = surface(world, position.x() + x, position.y(), position.z() + z);
                if (surface == null) {
                    continue;
                }
                if (x == 0 && z == 0) {
                    middle = surface.getBlockData();
                    continue;
                }
                Block above = surface.getRelative(BlockFace.UP);
                blocks.add(new GroundBlock(x, surface.getY() - position.y(), z));
                looks.add(Look.block(surface.getBlockData(), above.getLightFromBlocks(), above.getLightFromSky()));
            }
        }
        return new Ground(List.copyOf(blocks), List.copyOf(looks), Optional.ofNullable(middle));
    }

    /** Never loads a chunk: a gap in the wave is better than a lag spike. */
    private static Block surface(World world, int x, int y, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        for (int height = y + SEARCH_UP; height >= y - SEARCH_DOWN; height--) {
            Block block = world.getBlockAt(x, height, z);
            if (block.isSolid() && !block.getRelative(BlockFace.UP).isSolid()) {
                return block;
            }
        }
        return null;
    }
}
