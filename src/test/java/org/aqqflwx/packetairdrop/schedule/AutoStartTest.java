package org.aqqflwx.packetairdrop.schedule;

import org.aqqflwx.packetairdrop.location.LaunchResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AutoStartTest {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final Instant START = Instant.parse("2026-12-23T08:00:00Z");

    private final List<Instant> launches = new ArrayList<>();
    private Instant now = START;
    private int online = 10;
    private ScheduleSettings settings = every(Duration.ofHours(1), 5);
    private final Logger logger = Logger.getAnonymousLogger();
    private final AutoStart autoStart = new AutoStart(() -> settings, () -> now, () -> online, () -> {
        launches.add(now);
        return CompletableFuture.completedFuture(LaunchResult.STARTED);
    }, logger);

    @Test
    void startsOnceEveryInterval() {
        play(Duration.ofMinutes(185));

        assertEquals(List.of(at("09:00"), at("10:00"), at("11:00")), launches);
    }

    @Test
    void startsAtGivenTimesOfTheZone() {
        settings = daily(LocalTime.of(12, 0), LocalTime.of(18, 30));

        play(Duration.ofHours(30));

        assertEquals(List.of(at("09:00"), at("15:30"), at("09:00").plus(Duration.ofDays(1))), launches);
    }

    @Test
    void skipsWhenThereAreFewPlayersAndTriesNextTime() {
        logger.setUseParentHandlers(false);
        online = 4;
        play(Duration.ofMinutes(70));
        assertEquals(List.of(), launches);

        online = 5;
        play(Duration.ofMinutes(60));
        assertEquals(List.of(at("10:00")), launches);
    }

    @Test
    void reloadWithoutChangesDoesNotRestartTheCountdown() {
        play(Duration.ofMinutes(50));
        settings = every(Duration.ofHours(1), 5);
        play(Duration.ofMinutes(15));

        assertEquals(List.of(at("09:00")), launches);
    }

    @Test
    void newSettingsApplyAtOnce() {
        play(Duration.ofMinutes(50));
        settings = every(Duration.ofMinutes(30), 5);
        play(Duration.ofMinutes(31));
        assertEquals(1, launches.size());

        settings = ScheduleSettings.disabled();
        play(Duration.ofHours(5));
        assertEquals(1, launches.size());
    }

    @Test
    void longFreezeDoesNotCauseSeveralStarts() {
        play(Duration.ofMinutes(1));
        now = now.plus(Duration.ofHours(10));
        play(Duration.ofMinutes(1));

        assertEquals(1, launches.size());
    }

    @Test
    void timeThatDoesNotExistOnDaylightSavingDayStillWorks() {
        ScheduleSettings berlin = new ScheduleSettings(true, ScheduleMode.TIMES, Duration.ofHours(1),
                List.of(LocalTime.of(2, 30)), ZoneId.of("Europe/Berlin"), 0);

        // On 28 March 2027 clocks in Berlin jump from 02:00 to 03:00
        assertEquals(Optional.of(Instant.parse("2027-03-28T01:30:00Z")),
                berlin.nextAfter(Instant.parse("2027-03-28T00:00:00Z")));
    }

    /** One step is one second, that is, one check. */
    private void play(Duration duration) {
        for (long second = 0; second < duration.toSeconds(); second++) {
            for (int tick = 0; tick < 20; tick++) {
                autoStart.tick();
            }
            now = now.plusSeconds(1);
        }
    }

    private static Instant at(String utcTime) {
        return Instant.parse("2026-12-23T" + utcTime + ":00Z");
    }

    private static ScheduleSettings every(Duration interval, int minPlayers) {
        return new ScheduleSettings(true, ScheduleMode.INTERVAL, interval, List.of(), MOSCOW, minPlayers);
    }

    private static ScheduleSettings daily(LocalTime... times) {
        return new ScheduleSettings(true, ScheduleMode.TIMES, Duration.ofHours(1), List.of(times), MOSCOW, 0);
    }
}
