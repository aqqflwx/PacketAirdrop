package org.aqqflwx.packetairdrop.location;

import lombok.RequiredArgsConstructor;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Set;

/** Reads a chunk that is already loaded: the caller is responsible for that. */
@RequiredArgsConstructor
final class WorldTerrain implements Terrain {

    private static final int MAX_PLANT_HEIGHT = 3;
    /** Bedrock on top means the roof of the Nether. */
    private static final Set<Material> UNSUITABLE = EnumSet.of(Material.BEDROCK, Material.CACTUS, Material.MAGMA_BLOCK,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.POINTED_DRIPSTONE);

    private final World world;

    @Override
    public @NotNull Surface surfaceAt(int x, int z) {
        Block block = world.getBlockAt(x, world.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE), z);
        for (int i = 0; i < MAX_PLANT_HEIGHT && isPlant(block); i++) {
            block = block.getRelative(BlockFace.DOWN);
        }
        return new Surface(kindOf(block), block.getY());
    }

    private static boolean isPlant(Block block) {
        return !block.isEmpty() && !block.isLiquid() && block.isPassable();
    }

    private static Kind kindOf(Block block) {
        if (block.isLiquid() || block.getBlockData() instanceof Waterlogged data && data.isWaterlogged()) {
            return Kind.LIQUID;
        }
        Material material = block.getType();
        return material.isSolid() && !Tag.LEAVES.isTagged(material) && !UNSUITABLE.contains(material)
                ? Kind.GROUND : Kind.UNSUITABLE;
    }
}
