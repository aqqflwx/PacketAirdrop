package org.aqqflwx.packetairdrop.schedule;

import lombok.RequiredArgsConstructor;
import org.aqqflwx.packetairdrop.location.LaunchResult;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.InstantSource;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Starts airdrops on schedule. A run that is missed for any reason is not made up for: the next one comes on time. */
@RequiredArgsConstructor
public final class AutoStart {

    private static final int CHECK_PERIOD_TICKS = 20;

    private final Supplier<ScheduleSettings> currentSettings;
    private final InstantSource clock;
    private final IntSupplier onlinePlayers;
    private final Supplier<CompletableFuture<LaunchResult>> launcher;
    private final Logger logger;

    private int ticks;
    private ScheduleSettings settings;
    private Instant next;

    /** Must be called every tick. */
    public void tick() {
        if (ticks++ % CHECK_PERIOD_TICKS != 0) {
            return;
        }
        Instant now = clock.instant();
        ScheduleSettings latest = currentSettings.get();
        // A reload that changes something else must not restart the countdown
        if (!latest.equals(settings)) {
            settings = latest;
            next = settings.nextAfter(now).orElse(null);
        } else if (next != null && !now.isBefore(next)) {
            next = settings.nextAfter(now).orElse(null);
            run();
        }
    }

    private void run() {
        int online = onlinePlayers.getAsInt();
        if (online < settings.minPlayers()) {
            logger.info("Scheduled airdrop skipped: " + online + " of " + settings.minPlayers()
                    + " required players are online");
            return;
        }
        launcher.get().whenComplete((result, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Scheduled airdrop failed", error);
            } else if (result != LaunchResult.STARTED) {
                logger.warning("Scheduled airdrop did not start: " + describe(result));
            }
        });
    }

    private static @NotNull String describe(@NotNull LaunchResult result) {
        return switch (result) {
            case STARTED -> "it did";
            case ALREADY_RUNNING -> "another one is still running";
            case ALREADY_SEARCHING -> "a place for another one is being looked for";
            case NO_LOOT -> "there is no usable loot in config.yml";
            case NO_WORLD -> "the world is not loaded, check the location section of config.yml and points.yml";
            case NO_PLACE -> "no suitable place found, check the radius and max-attempts in config.yml";
            case NO_POINTS -> "there are no points, add them with /airdrop point add <name>";
            case CANCELLED -> "cancelled";
        };
    }
}
