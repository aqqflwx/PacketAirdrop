package org.aqqflwx.packetairdrop.location;

import org.jetbrains.annotations.NotNull;

import java.util.random.RandomGenerator;

/** A random place between two radiuses. */
record RandomColumn(int x, int z) {

    private static final int CHUNK_SIZE = 16;

    static @NotNull RandomColumn pick(@NotNull RandomSettings settings, @NotNull RandomGenerator random) {
        double min = (double) settings.minRadius() * settings.minRadius();
        double max = (double) settings.maxRadius() * settings.maxRadius();
        // The square root makes all places equally likely, otherwise most capsules would land near the middle
        double radius = Math.sqrt(min + (max - min) * random.nextDouble());
        double angle = 2 * Math.PI * random.nextDouble();
        return new RandomColumn(
                awayFromChunkEdge(settings.centerX() + (int) Math.round(radius * Math.cos(angle))),
                awayFromChunkEdge(settings.centerZ() + (int) Math.round(radius * Math.sin(angle))));
    }

    /** Then everything LandingRule looks at is in one chunk, and no other has to be loaded. */
    private static int awayFromChunkEdge(int coordinate) {
        int inChunk = Math.floorMod(coordinate, CHUNK_SIZE);
        return coordinate - inChunk + Math.clamp(inChunk, LandingRule.REACH, CHUNK_SIZE - 1 - LandingRule.REACH);
    }
}
