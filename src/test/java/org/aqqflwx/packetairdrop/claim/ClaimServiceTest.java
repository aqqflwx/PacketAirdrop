package org.aqqflwx.packetairdrop.claim;

import org.aqqflwx.packetairdrop.event.Airdrop;
import org.aqqflwx.packetairdrop.event.AirdropPhase;
import org.aqqflwx.packetairdrop.event.AirdropPosition;
import org.aqqflwx.packetairdrop.event.AirdropService;
import org.aqqflwx.packetairdrop.event.PhaseDurations;
import org.aqqflwx.packetairdrop.loot.IntRange;
import org.aqqflwx.packetairdrop.loot.LootEntry;
import org.aqqflwx.packetairdrop.loot.LootTable;
import org.aqqflwx.packetairdrop.loot.Rarity;
import org.aqqflwx.packetairdrop.loot.RolledLoot;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

class ClaimServiceTest {

    private static final LootTable LOOT = new LootTable(new IntRange(5, 5), List.of(
            new LootEntry(NamespacedKey.minecraft("diamond"), new IntRange(1, 64), 1, Rarity.RARE, Map.of())));

    private final Logger logger = Logger.getAnonymousLogger();
    private final AirdropService airdrops = new AirdropService(List.of(), logger);
    private final List<String> recorded = new ArrayList<>();
    private final TestPlayer alice = new TestPlayer("Alice");
    private final TestPlayer bob = new TestPlayer("Bob");
    private int now = 1000;
    private final ClaimService claims = new ClaimService(airdrops, new ClaimCooldown(() -> now),
            (airdrop, index, receiver) -> recorded.add(receiver.name() + " " + index), logger);

    private Airdrop airdrop;

    @BeforeEach
    void open() {
        logger.setUseParentHandlers(false);
        airdrop = start();
        airdrops.jumpTo(AirdropPhase.OPEN);
    }

    @Test
    void givesTheItemOnceAndRecordsIt() {
        assertEquals(ClaimResult.CLAIMED, claim(alice, 2));

        assertEquals(List.of(airdrop.getLoot().get(2)), alice.items);
        assertEquals(List.of("Alice 2"), recorded);
        assertTrue(airdrop.isTaken(2));
    }

    @Test
    void twoPlayersInOneTickGetOneItem() {
        assertEquals(ClaimResult.CLAIMED, claim(alice, 0));
        assertEquals(ClaimResult.TAKEN, claim(bob, 0));

        assertEquals(1, alice.items.size());
        assertEquals(0, bob.items.size());
        assertEquals(1, recorded.size());
    }

    @Test
    void waitsHalfASecondBetweenClaimsOfOnePlayer() {
        assertEquals(ClaimResult.CLAIMED, claim(alice, 0));
        assertEquals(ClaimResult.TOO_FAST, claim(alice, 1));
        assertEquals(ClaimResult.CLAIMED, claim(bob, 1));
        now += 9;
        assertEquals(ClaimResult.TOO_FAST, claim(alice, 2));
        now += 1;
        assertEquals(ClaimResult.CLAIMED, claim(alice, 2));
    }

    @Test
    void refusalDoesNotStartTheCooldown() {
        alice.hasSpace = false;
        assertEquals(ClaimResult.NO_SPACE, claim(alice, 0));
        assertFalse(airdrop.isTaken(0));

        alice.hasSpace = true;
        assertEquals(ClaimResult.CLAIMED, claim(alice, 0));
    }

    @Test
    void fullInventoryGetsTheSameAnswerForEveryItem() {
        alice.hasSpace = false;

        for (int index = 0; index < airdrop.getLoot().size(); index++) {
            assertEquals(ClaimResult.NO_SPACE, claim(alice, index));
        }
        assertNothingGiven();
    }

    @Test
    void farPlayerGetsNothing() {
        alice.near = false;

        assertEquals(ClaimResult.TOO_FAR, claim(alice, 0));

        assertNothingGiven();
    }

    @ParameterizedTest
    @EnumSource(mode = EXCLUDE, names = {"OPEN", "FINISHED", "ABORTED"})
    void nothingCanBeTakenOutsideOpenPhase(AirdropPhase phase) {
        airdrops.jumpTo(phase);

        assertEquals(ClaimResult.CLOSED, claim(alice, 0));
        assertFalse(airdrops.take(0));

        assertNothingGiven();
    }

    @Test
    void nothingCanBeTakenAfterStop() {
        airdrops.stop();

        assertEquals(ClaimResult.CLOSED, claim(alice, 0));

        assertNothingGiven();
    }

    @Test
    void menuOfThePreviousAirdropDoesNotWork() {
        airdrops.stop();
        start();
        airdrops.jumpTo(AirdropPhase.OPEN);

        assertEquals(ClaimResult.CLOSED, claims.claim(alice, airdrop.getId(), 0));

        assertNothingGiven();
        assertFalse(airdrops.getCurrent().isTaken(0));
    }

    @Test
    void takenItemStaysTakenWhenOpenPhaseIsReplayed() {
        claim(alice, 0);
        airdrops.jumpTo(AirdropPhase.SEALED);
        airdrops.jumpTo(AirdropPhase.OPEN);

        assertEquals(ClaimResult.TAKEN, claim(bob, 0));
    }

    @Test
    void failureWhileGivingLosesTheItemInsteadOfDoublingIt() {
        alice.broken = true;
        assertEquals(ClaimResult.CLOSED, claim(alice, 0));

        assertEquals(ClaimResult.TAKEN, claim(bob, 0));
        assertNothingGiven();
    }

    @Test
    void failingListenerDoesNotTakeTheItemBackOrGiveItAgain() {
        ClaimService failing = new ClaimService(airdrops, new ClaimCooldown(() -> now), (drop, index, receiver) -> {
            throw new IllegalStateException("test");
        }, logger);

        assertEquals(ClaimResult.CLAIMED, failing.claim(alice, airdrop.getId(), 0));
        assertEquals(ClaimResult.TAKEN, failing.claim(bob, airdrop.getId(), 0));
        assertEquals(1, alice.items.size());
    }

    @Test
    void capsuleClosesOneTickAfterTheLastItem() {
        for (int index = 0; index < airdrop.getLoot().size(); index++) {
            airdrops.tick();
            assertEquals(AirdropPhase.OPEN, airdrop.getPhase());
            assertEquals(ClaimResult.CLAIMED, claim(alice, index));
            now += ClaimCooldown.TICKS;
        }
        // Not inside the click itself: menus must not be closed while Bukkit is handling a click
        assertEquals(AirdropPhase.OPEN, airdrop.getPhase());

        airdrops.tick();

        assertEquals(AirdropPhase.COLLAPSE, airdrop.getPhase());
        assertEquals(airdrop.getLoot(), alice.items);
    }

    @Test
    void indexOutsideTheLootIsRejected() {
        assertFalse(airdrops.take(-1));
        assertFalse(airdrops.take(airdrop.getLoot().size()));
        airdrops.stop();
        assertNull(airdrops.getCurrent());
        assertFalse(airdrops.take(0));
    }

    private Airdrop start() {
        airdrops.start(new AirdropPosition("world", 0, 64, 0), PhaseDurations.ofSeconds(1, 1, 60), LOOT, 42);
        return airdrops.getCurrent();
    }

    private ClaimResult claim(TestPlayer player, int index) {
        return claims.claim(player, airdrop.getId(), index);
    }

    private void assertNothingGiven() {
        assertEquals(List.of(), alice.items);
        assertEquals(List.of(), bob.items);
        assertEquals(List.of(), recorded);
    }

    private static final class TestPlayer implements Receiver {

        private final UUID id = UUID.randomUUID();
        private final String name;
        private final List<RolledLoot> items = new ArrayList<>();
        private boolean near = true;
        private boolean hasSpace = true;
        private boolean broken;

        private TestPlayer(String name) {
            this.name = name;
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public boolean canReach(AirdropPosition position) {
            return near;
        }

        @Override
        public boolean hasEmptySlot() {
            return hasSpace;
        }

        @Override
        public void give(RolledLoot loot) {
            if (broken) {
                throw new IllegalStateException("test");
            }
            items.add(loot);
        }
    }
}
