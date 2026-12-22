package org.aqqflwx.packetairdrop.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PhaseDurationsTest {

    private final PhaseDurations durations = PhaseDurations.ofSeconds(10, 24, 30);

    @ParameterizedTest
    @CsvSource({
            "ANNOUNCED, 200", "RIFT, 60", "FALLING, 60", "HOVER, 20", "IMPACT, 30",
            "SEALED, 480", "BLOOM, 40", "OPEN, 600", "COLLAPSE, 40"
    })
    void returnsTicksOfPhase(AirdropPhase phase, int ticks) {
        assertEquals(ticks, durations.ticks(phase));
    }

    @ParameterizedTest
    @EnumSource(names = {"FINISHED", "ABORTED"})
    void finalPhasesHaveNoDuration(AirdropPhase phase) {
        assertThrows(IllegalArgumentException.class, () -> durations.ticks(phase));
    }

    @Test
    void rejectsZeroDuration() {
        assertThrows(IllegalArgumentException.class, () -> PhaseDurations.ofSeconds(10, 0, 30));
    }
}
