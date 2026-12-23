package org.aqqflwx.packetairdrop.location;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.StartResult;
import org.bukkit.Server;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;

/** Starts an airdrop where the config says. Main thread only; futures complete on it too. */
@RequiredArgsConstructor
public final class AirdropLauncher {

    private final Server server;
    private final AirdropService airdrops;
    private final Function<AirdropPosition, StartResult> starter;
    private final Supplier<LocationSettings> settings;
    private final LandingPoints points;
    private final LocationFinder finder = new LocationFinder();

    /** The search in progress. Cancelling or finishing it replaces this value. */
    private Object search;
    private AirdropPosition lastPoint;

    public @NotNull CompletableFuture<LaunchResult> launch() {
        if (airdrops.getCurrent() != null) {
            return CompletableFuture.completedFuture(LaunchResult.ALREADY_RUNNING);
        }
        if (search != null) {
            return CompletableFuture.completedFuture(LaunchResult.ALREADY_SEARCHING);
        }
        LocationSettings current = settings.get();
        return switch (current.mode()) {
            case RANDOM -> launchAtRandomPlace(current.random());
            case POINTS -> launchAtPoint();
        };
    }

    /** Returns false if nothing was being looked for. */
    public boolean cancel() {
        boolean searching = search != null;
        search = null;
        return searching;
    }

    private CompletableFuture<LaunchResult> launchAtRandomPlace(RandomSettings random) {
        World world = server.getWorld(random.world());
        if (world == null) {
            return CompletableFuture.completedFuture(LaunchResult.NO_WORLD);
        }
        Object own = beginSearch();
        return finder.find(world, random, () -> search != own).handle((place, error) -> {
            if (search != own) {
                return LaunchResult.CANCELLED;
            }
            search = null;
            if (error != null) {
                throw new IllegalStateException("Search for a place failed", error);
            }
            return place.map(this::start).orElse(LaunchResult.NO_PLACE);
        });
    }

    private CompletableFuture<LaunchResult> launchAtPoint() {
        if (points.all().isEmpty()) {
            return CompletableFuture.completedFuture(LaunchResult.NO_POINTS);
        }
        List<AirdropPosition> usable = new ArrayList<>(points.all().values());
        usable.removeIf(point -> server.getWorld(point.world()) == null);
        if (usable.isEmpty()) {
            return CompletableFuture.completedFuture(LaunchResult.NO_WORLD);
        }
        if (usable.size() > 1) {
            usable.remove(lastPoint);
        }
        AirdropPosition point = usable.get(ThreadLocalRandom.current().nextInt(usable.size()));
        lastPoint = point;
        Object own = beginSearch();
        return server.getWorld(point.world()).getChunkAtAsync(point.x() >> 4, point.z() >> 4).handle((chunk, error) -> {
            if (search != own) {
                return LaunchResult.CANCELLED;
            }
            search = null;
            return start(point);
        });
    }

    private Object beginSearch() {
        search = new Object();
        return search;
    }

    private LaunchResult start(AirdropPosition position) {
        return switch (starter.apply(position)) {
            case STARTED -> LaunchResult.STARTED;
            case ALREADY_RUNNING -> LaunchResult.ALREADY_RUNNING;
            case NO_LOOT -> LaunchResult.NO_LOOT;
        };
    }
}
