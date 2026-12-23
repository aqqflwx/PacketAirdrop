package org.aqqflwx.packetairdrop.location;

import org.aqqflwx.packetairdrop.location.Terrain.Kind;
import org.aqqflwx.packetairdrop.location.Terrain.Surface;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.OptionalInt;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LandingTest {

    @Test
    void landsAboveFlatGround() {
        assertEquals(OptionalInt.of(65), LandingRule.landingHeight((x, z) -> new Surface(Kind.GROUND, 64), 8, 8));
    }

    @ParameterizedTest
    @EnumSource(names = {"LIQUID", "UNSUITABLE"})
    void rejectsBadGroundInTheMiddleAndAround(Kind kind) {
        assertEquals(OptionalInt.empty(), LandingRule.landingHeight((x, z) -> new Surface(kind, 64), 8, 8));
        assertEquals(OptionalInt.empty(), LandingRule.landingHeight(
                (x, z) -> new Surface(x == 11 && z == 5 ? kind : Kind.GROUND, 64), 8, 8));
    }

    @Test
    void acceptsGentleSlopeAndRejectsCliff() {
        assertTrue(LandingRule.landingHeight((x, z) -> new Surface(Kind.GROUND, x > 8 ? 66 : 64), 8, 8).isPresent());
        assertTrue(LandingRule.landingHeight((x, z) -> new Surface(Kind.GROUND, x > 8 ? 67 : 64), 8, 8).isEmpty());
        assertTrue(LandingRule.landingHeight((x, z) -> new Surface(Kind.GROUND, z < 8 ? 60 : 64), 8, 8).isEmpty());
    }

    @Test
    void randomColumnsFillTheRingEvenlyAndStayInsideOneChunk() {
        RandomSettings settings = new RandomSettings("world", 1000, -500, 300, 2500, 1, false);
        Random random = new Random(42);
        int inner = 0;
        int total = 20_000;
        for (int i = 0; i < total; i++) {
            RandomColumn column = RandomColumn.pick(settings, random);
            double distance = Math.hypot(column.x() - 1000, column.z() + 500);
            // Moving away from the edge of a chunk shifts a place by up to 3 blocks along each axis
            assertTrue(distance >= 300 - 5 && distance <= 2500 + 5, "distance " + distance);
            assertEquals(column.x() - 3 >> 4, column.x() + 3 >> 4);
            assertEquals(column.z() - 3 >> 4, column.z() + 3 >> 4);
            if (distance < 1400) {
                inner++;
            }
        }
        double expected = (1400.0 * 1400 - 300 * 300) / (2500.0 * 2500 - 300 * 300);
        assertEquals(expected, (double) inner / total, 0.02);
    }

    @Test
    void equalRadiusesGiveACircle() {
        RandomSettings settings = new RandomSettings("world", 0, 0, 500, 500, 1, false);

        RandomColumn column = RandomColumn.pick(settings, new Random(1));

        assertEquals(500, Math.hypot(column.x(), column.z()), 5);
    }
}
