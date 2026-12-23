package org.aqqflwx.packetairdrop.schedule;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

public record ScheduleSettings(boolean enabled, @NotNull ScheduleMode mode, @NotNull Duration interval,
                               @NotNull @Unmodifiable List<LocalTime> times, @NotNull ZoneId zone, int minPlayers) {

    public ScheduleSettings {
        times = List.copyOf(times);
    }

    public static @NotNull ScheduleSettings disabled() {
        return new ScheduleSettings(false, ScheduleMode.INTERVAL, Duration.ofHours(1), List.of(), ZoneId.of("Z"), 0);
    }

    /** The first moment strictly after {@code now} when an airdrop is due, or empty if it never is. */
    public @NotNull Optional<Instant> nextAfter(@NotNull Instant now) {
        if (!enabled) {
            return Optional.empty();
        }
        if (mode == ScheduleMode.INTERVAL) {
            return Optional.of(now.plus(interval));
        }
        ZonedDateTime local = now.atZone(zone);
        return times.stream()
                .map(time -> {
                    Instant today = local.toLocalDate().atTime(time).atZone(zone).toInstant();
                    return today.isAfter(now) ? today
                            : local.toLocalDate().plusDays(1).atTime(time).atZone(zone).toInstant();
                })
                .min(Instant::compareTo);
    }
}
