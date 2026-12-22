package org.aqqflwx.packetairdrop.render;

import org.aqqflwx.packetairdrop.scene.GroundWave;
import org.aqqflwx.packetairdrop.scene.LootOrbit;
import org.aqqflwx.packetairdrop.scene.Piece;
import org.aqqflwx.packetairdrop.scene.PieceKind;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Palette of the scene: dark stone against pink and violet light. */
final class Looks {

    private final Map<PieceKind, Look> blocks = new EnumMap<>(PieceKind.class);
    private final List<Look> items;
    private final List<Look> ground;

    Looks(@NotNull BlockData shard, @NotNull List<ItemStack> items, @NotNull List<Look> ground) {
        this.items = items.stream().map(Look::item).toList();
        this.ground = List.copyOf(ground);
        blocks.put(PieceKind.SHARD, Look.glowing(shard));
        blocks.put(PieceKind.SHARD_DIM, Look.block(Material.OBSIDIAN.createBlockData(), 3, 3));
        // Black that does not catch any light looks like a hole
        blocks.put(PieceKind.RIFT_VOID, Look.block(Material.BLACK_CONCRETE.createBlockData(), 0, 0));
        glow(PieceKind.CORE, Material.PEARLESCENT_FROGLIGHT);
        glow(PieceKind.SHELL, Material.PURPLE_STAINED_GLASS);
        // Long thin pieces need an even texture: any pattern turns into streaks when stretched
        glow(PieceKind.RING, Material.WHITE_CONCRETE);
        glow(PieceKind.STAR, Material.PURPLE_CONCRETE);
        glow(PieceKind.BEAM, Material.WHITE_CONCRETE);
        glow(PieceKind.BEAM_GLOW, Material.PURPLE_STAINED_GLASS);
        glow(PieceKind.BEAM_COMMON, Material.WHITE_STAINED_GLASS);
        glow(PieceKind.BEAM_RARE, Material.LIGHT_BLUE_STAINED_GLASS);
        glow(PieceKind.BEAM_LEGENDARY, Material.ORANGE_STAINED_GLASS);
        glow(PieceKind.RIFT_EDGE, Material.PEARLESCENT_FROGLIGHT);
        glow(PieceKind.TRAIL, Material.MAGENTA_STAINED_GLASS);
        glow(PieceKind.PETAL, Material.AMETHYST_BLOCK);
        glow(PieceKind.PETAL_INNER, Material.PEARLESCENT_FROGLIGHT);
    }

    @NotNull Look of(@NotNull Piece piece) {
        return switch (piece.kind()) {
            case ITEM -> items.get(piece.index() - LootOrbit.FIRST_INDEX);
            case GROUND -> ground.get(piece.index() - GroundWave.FIRST_INDEX);
            default -> blocks.get(piece.kind());
        };
    }

    private void glow(PieceKind kind, Material material) {
        blocks.put(kind, Look.glowing(material.createBlockData()));
    }
}
