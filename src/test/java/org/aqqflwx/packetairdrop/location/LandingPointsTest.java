package org.aqqflwx.packetairdrop.location;

import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LandingPointsTest {

    private static final AirdropPosition PLACE = new AirdropPosition("world", 10, 64, -20);

    @TempDir
    private Path folder;
    private Path file;
    private LandingPoints points;

    @BeforeEach
    void setUp() throws Exception {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        file = folder.resolve("points.yml");
        points = new LandingPoints(file.toFile(), logger);
        points.load();
    }

    @Test
    void pointsSurviveARestart() throws Exception {
        assertTrue(points.add("Spawn", PLACE));
        assertFalse(points.add("spawn", new AirdropPosition("other", 1, 2, 3)));

        LandingPoints reopened = new LandingPoints(file.toFile(), Logger.getAnonymousLogger());
        reopened.load();

        assertEquals(Map.of("spawn", PLACE), reopened.all());
        assertTrue(reopened.remove("SPAWN"));
        assertFalse(reopened.remove("spawn"));
        assertEquals(Map.of(), reopened.all());
    }

    @Test
    void changesMadeByHandAreNotLost() throws Exception {
        points.add("first", PLACE);
        Files.writeString(file, """
                # my comment

                points:
                  Manual: { world: nether, x: 1, y: 2, z: 3 }
                  unfinished: { world: nether }
                """);

        points.add("second", PLACE);

        assertEquals(List.of("Manual", "second"), List.copyOf(points.all().keySet()));
        assertTrue(Files.readString(file).contains("unfinished"));
        assertTrue(Files.readString(file).contains("# my comment"));
        assertTrue(points.remove("manual"));
    }

    @Test
    void brokenFileIsNeverOverwritten() throws Exception {
        points.add("first", PLACE);
        String broken = "points: { first: ";
        Files.writeString(file, broken);

        assertThrows(InvalidConfigurationException.class, () -> points.add("second", PLACE));
        assertThrows(InvalidConfigurationException.class, points::load);

        assertEquals(broken, Files.readString(file));
        assertEquals(Map.of("first", PLACE), points.all());
    }

    @Test
    void namesThatWouldBreakTheFileAreRejected() {
        assertTrue(LandingPoints.isValidName("North_gate-2"));
        for (String name : List.of("", "a.b", "a b", "точка", "a".repeat(33))) {
            assertFalse(LandingPoints.isValidName(name), name);
        }
    }
}
