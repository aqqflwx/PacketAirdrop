package org.aqqflwx.packetairdrop.location;

import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;

/** Looks for a random place. Chunks are loaded in the background one by one, blocks are read on the main thread. */
public final class LocationFinder {

    /** The future completes on the main thread, and is empty if there was no luck or the search was cancelled. */
    public @NotNull CompletableFuture<Optional<AirdropPosition>> find(@NotNull World world,
                                                                      @NotNull RandomSettings settings,
                                                                      @NotNull BooleanSupplier cancelled) {
        CompletableFuture<Optional<AirdropPosition>> result = new CompletableFuture<>();
        tryNext(new Search(world, settings, cancelled, result), 1);
        return result;
    }

    private record Search(World world, RandomSettings settings, BooleanSupplier cancelled,
                          CompletableFuture<Optional<AirdropPosition>> result) {
    }

    private static void tryNext(Search search, int firstAttempt) {
        World world = search.world();
        for (int attempt = firstAttempt; attempt <= search.settings().maxAttempts(); attempt++) {
            if (search.cancelled().getAsBoolean()) {
                break;
            }
            RandomColumn column = RandomColumn.pick(search.settings(), ThreadLocalRandom.current());
            if (!world.getWorldBorder().isInside(new Location(world, column.x() + 0.5, 0, column.z() + 0.5))) {
                continue;
            }
            int next = attempt + 1;
            // Without permission to generate, the chunk is null if nobody has been there
            world.getChunkAtAsync(column.x() >> 4, column.z() >> 4, search.settings().generateChunks())
                    .whenComplete((chunk, error) -> {
                        try {
                            OptionalInt height = chunk == null ? OptionalInt.empty()
                                    : LandingRule.landingHeight(new WorldTerrain(world), column.x(), column.z());
                            if (height.isPresent()) {
                                search.result().complete(Optional.of(new AirdropPosition(
                                        world.getName(), column.x(), height.getAsInt(), column.z())));
                            } else {
                                tryNext(search, next);
                            }
                        } catch (RuntimeException e) {
                            search.result().completeExceptionally(e);
                        }
                    });
            return;
        }
        search.result().complete(Optional.empty());
    }
}
