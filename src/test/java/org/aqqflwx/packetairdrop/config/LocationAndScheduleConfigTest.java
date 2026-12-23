package org.aqqflwx.packetairdrop.config;

import org.aqqflwx.packetairdrop.location.LocationMode;
import org.aqqflwx.packetairdrop.location.RandomSettings;
import org.aqqflwx.packetairdrop.schedule.ScheduleMode;
import org.aqqflwx.packetairdrop.schedule.ScheduleSettings;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocationAndScheduleConfigTest {

    private final List<String> problems = new ArrayList<>();

    @Test
    void bundledConfigIsRandomPlaceOnceAnHour() {
        ConfigReader reader = new ConfigReader(BundledConfig.config(), problems);

        assertEquals(new RandomSettings("world", 0, 0, 300, 2500, 100, false),
                LocationParser.parse(reader).random());
        ScheduleSettings schedule = ScheduleParser.parse(reader);
        assertTrue(schedule.enabled());
        assertEquals(ScheduleMode.INTERVAL, schedule.mode());
        assertEquals(Duration.ofHours(1), schedule.interval());
        assertEquals(5, schedule.minPlayers());
        assertEquals(List.of(), problems);
    }

    @Test
    void oldConfigDoesNotStartAirdropsByItself() throws Exception {
        assertFalse(schedule("").enabled());

        assertEquals(List.of("schedule: no such section; airdrops will not start by themselves"), problems);
    }

    @Test
    void readsTimesWithAndWithoutQuotes() throws Exception {
        ScheduleSettings schedule = schedule("schedule: { enabled: true, mode: times, min-players: 0, "
                + "time-zone: Europe/Moscow, times: [ '21:30', 18:30, 08:05, '0:00', 12:00, '12:00' ] }");

        assertEquals(List.of(LocalTime.MIDNIGHT, LocalTime.of(8, 5), LocalTime.NOON, LocalTime.of(18, 30),
                LocalTime.of(21, 30)), schedule.times());
        assertEquals(ZoneId.of("Europe/Moscow"), schedule.zone());
        assertEquals(List.of(), problems);
    }

    @Test
    void badTimesAreSkippedAndBadZoneIsReplaced() throws Exception {
        ScheduleSettings schedule = schedule("schedule: { enabled: true, mode: times, min-players: 1, "
                + "time-zone: Mars, times: [ '25:00', noon, '12:00', 5000 ] }");

        assertEquals(List.of(LocalTime.NOON), schedule.times());
        assertEquals(ZoneId.systemDefault(), schedule.zone());
        assertEquals(List.of("schedule.times[0]", "schedule.times[1]", "schedule.times[3]", "schedule.time-zone"),
                problems.stream().map(problem -> problem.substring(0, problem.indexOf(':'))).toList());
    }

    @Test
    void withoutUsableTimesScheduleIsOff() throws Exception {
        assertFalse(schedule("schedule: { enabled: true, mode: times, min-players: 1, times: [] }").enabled());

        assertEquals(1, problems.size());
    }

    @ParameterizedTest
    @CsvSource({"min-radius, -1", "max-radius, far", "max-attempts, 0", "generate-chunks, maybe", "center-x, 1.5"})
    void badLocationValueIsReported(String key, String value) throws Exception {
        YamlConfiguration config = BundledConfig.config();
        YamlConfiguration broken = new YamlConfiguration();
        broken.loadFromString("value: " + value);
        config.set("location.random." + key, broken.get("value"));

        assertEquals(new RandomSettings("world", 0, 0, 300, 2500, 100, false),
                LocationParser.parse(new ConfigReader(config, problems)).random());
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().startsWith("location.random." + key + ": "));
    }

    @Test
    void minRadiusAboveMaxIsReported() {
        YamlConfiguration config = BundledConfig.config();
        config.set("location.random.min-radius", 5000);

        RandomSettings random = LocationParser.parse(new ConfigReader(config, problems)).random();

        assertEquals(300, random.minRadius());
        assertEquals(1, problems.size());
    }

    @Test
    void randomSettingsAreNotCheckedInPointsMode() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("location: { mode: points }");

        assertEquals(LocationMode.POINTS, LocationParser.parse(new ConfigReader(config, problems)).mode());
        assertEquals(List.of(), problems);
    }

    private ScheduleSettings schedule(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return ScheduleParser.parse(new ConfigReader(config, problems));
    }
}
