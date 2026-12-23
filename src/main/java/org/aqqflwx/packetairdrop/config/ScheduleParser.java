package org.aqqflwx.packetairdrop.config;

import lombok.experimental.UtilityClass;
import org.aqqflwx.packetairdrop.schedule.ScheduleMode;
import org.aqqflwx.packetairdrop.schedule.ScheduleSettings;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.TreeSet;

@UtilityClass
class ScheduleParser {

    private static final int DEFAULT_INTERVAL_MINUTES = 60;
    private static final int DEFAULT_MIN_PLAYERS = 5;
    private static final int WEEK_IN_MINUTES = 7 * 24 * 60;
    private static final int MINUTES_IN_DAY = 24 * 60;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    ScheduleSettings parse(ConfigReader reader) {
        // Not "using defaults": airdrops must not start by themselves after an update of the plugin
        if (!reader.hasSection("schedule", "airdrops will not start by themselves")) {
            return ScheduleSettings.disabled();
        }
        boolean enabled = reader.flag("schedule.enabled", false);
        if (!enabled) {
            return ScheduleSettings.disabled();
        }
        ScheduleMode mode = reader.choice("schedule.mode", ScheduleMode.INTERVAL);
        int minPlayers = reader.integer("schedule.min-players", 0, 10_000, DEFAULT_MIN_PLAYERS);
        if (mode == ScheduleMode.INTERVAL) {
            Duration interval = Duration.ofMinutes(reader.integer("schedule.interval-minutes", 1, WEEK_IN_MINUTES,
                    DEFAULT_INTERVAL_MINUTES));
            return new ScheduleSettings(true, mode, interval, List.of(), ZoneId.systemDefault(), minPlayers);
        }
        List<LocalTime> times = parseTimes(reader);
        if (times.isEmpty()) {
            reader.report("schedule.times: no usable times, airdrops will not start by themselves");
            return ScheduleSettings.disabled();
        }
        return new ScheduleSettings(true, mode, Duration.ofMinutes(DEFAULT_INTERVAL_MINUTES), times, parseZone(reader),
                minPlayers);
    }

    private List<LocalTime> parseTimes(ConfigReader reader) {
        TreeSet<LocalTime> times = new TreeSet<>();
        if (reader.raw("schedule.times") instanceof List<?> values) {
            for (int i = 0; i < values.size(); i++) {
                LocalTime time = parseTime(values.get(i));
                if (time == null) {
                    reader.report("schedule.times[" + i + "]: expected a time like 18:30, got "
                            + ConfigReader.describe(values.get(i)) + "; skipped");
                } else {
                    times.add(time);
                }
            }
        }
        return List.copyOf(times);
    }

    /** Without quotes YAML reads 18:30 as a number in base 60, that is, as minutes since midnight. */
    private LocalTime parseTime(Object value) {
        if (ConfigReader.isIntBetween(value, 0, MINUTES_IN_DAY - 1)) {
            return LocalTime.MIDNIGHT.plusMinutes((int) value);
        }
        try {
            return value instanceof String text ? LocalTime.parse(text.strip(), TIME) : null;
        } catch (DateTimeException e) {
            return null;
        }
    }

    private ZoneId parseZone(ConfigReader reader) {
        Object value = reader.raw("schedule.time-zone");
        if (value == null || value instanceof String text && text.isBlank()) {
            return ZoneId.systemDefault();
        }
        try {
            return ZoneId.of(String.valueOf(value));
        } catch (DateTimeException e) {
            reader.report("schedule.time-zone", "a name like Europe/Moscow", value,
                    "the time zone of the server, " + ZoneId.systemDefault());
            return ZoneId.systemDefault();
        }
    }
}
