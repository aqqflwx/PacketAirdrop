package org.aqqflwx.packetairdrop.scene;

/** What a piece looks like; the renderer decides which block or item that is. */
public enum PieceKind {
    CORE,
    SHELL,
    SHARD,
    /** A shard that has gone out and is about to drop. */
    SHARD_DIM,
    RING,
    STAR,
    BEAM,
    BEAM_GLOW,
    BEAM_COMMON,
    BEAM_RARE,
    BEAM_LEGENDARY,
    RIFT_VOID,
    RIFT_EDGE,
    TRAIL,
    PETAL,
    PETAL_INNER,
    /** Loot, {@code index - LootOrbit.FIRST_INDEX} is its number. */
    ITEM,
    /** Copy of a real block, {@code index - GroundWave.FIRST_INDEX} is its number. */
    GROUND
}
