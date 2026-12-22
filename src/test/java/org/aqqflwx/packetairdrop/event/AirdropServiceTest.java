package org.aqqflwx.packetairdrop.event;

import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.aqqflwx.packetairdrop.event.AirdropPhase.ABORTED;
import static org.aqqflwx.packetairdrop.event.AirdropPhase.ANNOUNCED;
import static org.aqqflwx.packetairdrop.event.AirdropPhase.FINISHED;
import static org.aqqflwx.packetairdrop.event.AirdropPhase.RIFT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

class AirdropServiceTest {

    private static final long SEED = 42;
    private static final AirdropPosition POSITION = new AirdropPosition("world", 10, 64, -20);
    private static final PhaseDurations DURATIONS = PhaseDurations.ofSeconds(1, 2, 3);
    private static final LootTable LOOT = new LootTable(new IntRange(3, 9), List.of(
            new LootEntry(NamespacedKey.minecraft("diamond"), new IntRange(1, 64), 1, Rarity.RARE, Map.of())));

    private final List<AirdropPhase> seen = new ArrayList<>();
    private final List<LogRecord> logged = new ArrayList<>();
    private final Logger logger = Logger.getAnonymousLogger();

    private AirdropService service;

    @BeforeEach
    void setUp() {
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord entry) {
                logged.add(entry);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        service = serviceWith((airdrop, phase) -> seen.add(phase));
    }

    @Test
    void playsEveryPhaseForItsExactDuration() {
        List<String> timeline = new ArrayList<>();
        int[] tick = {0};
        service = serviceWith((airdrop, phase) -> timeline.add(tick[0] + " " + phase));

        start();
        while (service.getCurrent() != null) {
            tick[0]++;
            service.tick();
        }

        assertEquals(List.of("0 ANNOUNCED", "20 RIFT", "80 FALLING", "140 HOVER", "160 IMPACT", "190 SEALED",
                "230 BLOOM", "270 OPEN", "330 COLLAPSE", "370 FINISHED"), timeline);
    }

    @ParameterizedTest
    @EnumSource(mode = EXCLUDE, names = {"FINISHED", "ABORTED"})
    void stopAbortsFromAnyPhase(AirdropPhase phase) {
        start();
        tickUntil(phase);
        Airdrop airdrop = service.getCurrent();

        assertTrue(service.stop());

        assertEquals(ABORTED, airdrop.getPhase());
        assertEquals(phasesUpTo(phase, ABORTED), seen);
        assertNull(service.getCurrent());
        service.tick();
        assertEquals(ABORTED, seen.getLast());
    }

    @ParameterizedTest
    @EnumSource(mode = EXCLUDE, names = {"FINISHED", "ABORTED"})
    void stopFromListenerSkipsTheAbandonedPhaseForOthers(AirdropPhase phase) {
        List<AirdropPhase> stopperSeen = new ArrayList<>();
        service = serviceWith(
                (airdrop, entered) -> {
                    stopperSeen.add(entered);
                    if (entered == phase) {
                        assertTrue(service.stop());
                    }
                },
                (airdrop, entered) -> seen.add(entered));

        assertEquals(StartResult.STARTED, start());
        tickUntilOver();

        assertEquals(phasesUpTo(phase, ABORTED), stopperSeen);
        List<AirdropPhase> expected = phasesUpTo(phase, ABORTED);
        expected.remove(phase);
        assertEquals(expected, seen);
        assertEquals(List.of(), logged);
    }

    @Test
    void failingListenerIsLoggedAndDoesNotBreakTheAirdrop() {
        RuntimeException failure = new RuntimeException("test");
        service = serviceWith(
                (airdrop, phase) -> {
                    throw failure;
                },
                (airdrop, phase) -> seen.add(phase));

        assertEquals(StartResult.STARTED, start());
        tickUntilOver();

        assertEquals(phasesUpTo(AirdropPhase.COLLAPSE, FINISHED), seen);
        assertEquals(seen.size(), logged.size());
        assertTrue(logged.stream().allMatch(entry -> entry.getThrown() == failure));
    }

    @Test
    void errorInListenerDoesNotBlockTheNextAirdrop() {
        service = serviceWith((airdrop, phase) -> {
            if (phase == ABORTED) {
                throw new AssertionError("test");
            }
        });
        start();

        assertThrows(AssertionError.class, service::stop);

        assertEquals(StartResult.STARTED, start());
    }

    @Test
    void secondStartIsRejectedAndChangesNothing() {
        start();
        tickUntil(RIFT);
        Airdrop airdrop = service.getCurrent();

        assertEquals(StartResult.ALREADY_RUNNING, start());

        assertSame(airdrop, service.getCurrent());
        assertEquals(RIFT, airdrop.getPhase());
        assertEquals(List.of(ANNOUNCED, RIFT), seen);
    }

    @ParameterizedTest
    @EnumSource(names = {"FINISHED", "ABORTED"})
    void newAirdropCanStartAfterThePreviousOne(AirdropPhase ending) {
        start();
        Airdrop first = service.getCurrent();
        if (ending == ABORTED) {
            service.stop();
        } else {
            tickUntilOver();
        }
        assertEquals(ending, first.getPhase());
        seen.clear();

        assertEquals(StartResult.STARTED, start());

        assertNotSame(first, service.getCurrent());
        tickUntilOver();
        assertEquals(phasesUpTo(AirdropPhase.COLLAPSE, FINISHED), seen);
    }

    @ParameterizedTest
    @EnumSource(names = {"FINISHED", "ABORTED"})
    void listenerCannotRestartOrStopWhileTheAirdropIsEnding(AirdropPhase ending) {
        List<Object> results = new ArrayList<>();
        service = serviceWith(
                (airdrop, phase) -> {
                    if (phase.isFinal()) {
                        results.add(start());
                        results.add(service.stop());
                    }
                },
                (airdrop, phase) -> seen.add(phase));
        start();
        if (ending == ABORTED) {
            service.stop();
        } else {
            tickUntilOver();
        }

        assertEquals(List.of(StartResult.ALREADY_RUNNING, false), results);
        assertEquals(ending, seen.getLast());
        assertNull(service.getCurrent());
    }

    @Test
    void doesNotStartWithoutLoot() {
        LootTable empty = new LootTable(new IntRange(1, 1), List.of());

        assertEquals(StartResult.NO_LOOT, service.start(POSITION, DURATIONS, empty, SEED));

        assertNull(service.getCurrent());
        assertEquals(List.of(), seen);
    }

    @Test
    void doesNothingWithoutAnAirdrop() {
        service.tick();

        assertFalse(service.stop());
        assertEquals(List.of(), seen);
    }

    @Test
    void sameSeedGivesSameLoot() {
        start();
        Airdrop first = service.getCurrent();
        service.stop();
        start();

        assertEquals(first.getLoot(), service.getCurrent().getLoot());
    }

    @Test
    void ticksUntilMatchesTheActualNumberOfTicks() {
        start();
        Airdrop airdrop = service.getCurrent();
        for (int left = 270; left > 0; left--) {
            assertEquals(left, airdrop.ticksUntil(AirdropPhase.OPEN));
            service.tick();
        }

        assertEquals(AirdropPhase.OPEN, airdrop.getPhase());
        assertThrows(IllegalArgumentException.class, () -> airdrop.ticksUntil(AirdropPhase.OPEN));
        assertThrows(IllegalArgumentException.class, () -> airdrop.ticksUntil(ABORTED));
    }

    private AirdropService serviceWith(AirdropListener... listeners) {
        return new AirdropService(List.of(listeners), logger);
    }

    private StartResult start() {
        return service.start(POSITION, DURATIONS, LOOT, SEED);
    }

    private void tickUntil(AirdropPhase phase) {
        while (service.getCurrent().getPhase() != phase) {
            service.tick();
            assertNotNull(service.getCurrent(), () -> phase + " was never reached");
        }
    }

    private void tickUntilOver() {
        for (int i = 0; i < 1000 && service.getCurrent() != null; i++) {
            service.tick();
        }
        assertNull(service.getCurrent(), "The airdrop never ended");
    }

    private static List<AirdropPhase> phasesUpTo(AirdropPhase last, AirdropPhase ending) {
        List<AirdropPhase> phases = new ArrayList<>(Arrays.asList(AirdropPhase.values()).subList(0, last.ordinal() + 1));
        phases.add(ending);
        return phases;
    }
}
