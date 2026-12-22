package org.aqqflwx.packetairdrop.storage;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The same behaviour is expected from both databases. Every test starts with an empty one. */
abstract class StorageContract {

    private static final Duration LONG = Duration.ofSeconds(10);

    private static final UUID AIRDROP = new UUID(0, 1);
    private static final UUID STEVE = new UUID(1, 1);
    private static final UUID ALEX = new UUID(1, 2);
    private static final UUID HEROBRINE = new UUID(1, 3);

    protected final LogCapture log = new LogCapture();

    @TempDir
    protected Path folder;

    protected abstract StorageSettings settings();

    /** A connection that does not depend on the code under test. */
    protected abstract Connection connect() throws SQLException;


    @Test
    void savesAirdropClaimAndStats() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(new AirdropRecord(AIRDROP, "arena", -11, 64, 20, 1000));
            storage.claimed(claim(3, STEVE, "Steve", true));
            storage.airdropEnded(AIRDROP, false, 2000);
        }

        assertEquals(List.of(AIRDROP + "|arena|-11|64|20|FINISHED|1000|2000"), rows("""
                SELECT id, world, x, y, z, status, created_at, finished_at FROM airdrops"""));
        assertEquals(List.of(AIRDROP + "|3|" + STEVE + "|minecraft:diamond|5|RARE|1500"), rows("""
                SELECT airdrop_id, slot, player_id, item, amount, rarity, claimed_at FROM airdrop_claims"""));
        assertEquals(List.of(STEVE + "|Steve|1|1"), stats());
        assertEquals(List.of(), log.messages());
    }

    @Test
    void migrationsAreAppliedOnceAndDataSurvivesReopening() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.claimed(claim(0, STEVE, "Steve", false));
        }
        List<String> versions = rows("SELECT version, applied_at FROM schema_version ORDER BY version");

        try (Storage storage = open()) {
            assertEquals(List.of(new PlayerStats(STEVE, "Steve", 1, 0)), get(storage.top(10)));
        }

        assertEquals(Migrations.FILES.size(), versions.size());
        assertEquals(versions, rows("SELECT version, applied_at FROM schema_version ORDER BY version"));
    }

    @Test
    void newerSchemaIsRefused() throws Exception {
        open().close();
        execute("INSERT INTO schema_version (version, applied_at) VALUES (99, 0)");

        SQLException error = assertThrows(SQLException.class, this::open);

        assertTrue(error.getMessage().contains("version 99"), error::getMessage);
    }

    @Test
    void unfinishedAirdropsAreAbortedOnOpen() throws Exception {
        UUID finished = new UUID(0, 2);
        UUID stopped = new UUID(0, 3);
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.airdropStarted(airdrop(finished));
            storage.airdropEnded(finished, false, 2000);
            storage.airdropStarted(airdrop(stopped));
            storage.airdropEnded(stopped, true, 3000);
        }
        assertEquals(List.of("RUNNING|null", "FINISHED|2000", "ABORTED|3000"),
                rows("SELECT status, finished_at FROM airdrops ORDER BY id"));

        open().close();

        assertEquals(List.of("ABORTED", "FINISHED", "ABORTED"), rows("SELECT status FROM airdrops ORDER BY id"));
        assertEquals(List.of("2000", "3000"),
                rows("SELECT finished_at FROM airdrops WHERE finished_at < 4000 ORDER BY id"));
        assertEquals(1, log.messages().size(), () -> log.messages().toString());
    }

    @Test
    void duplicateClaimDoesNotCountTwice() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.claimed(claim(0, STEVE, "Steve", true));
            storage.claimed(claim(0, STEVE, "Steve", true));
            storage.claimed(claim(0, ALEX, "Alex", true));
        }

        assertEquals(List.of(STEVE.toString()), rows("SELECT player_id FROM airdrop_claims"));
        assertEquals(List.of(STEVE + "|Steve|1|1"), stats());
        assertEquals(2, log.messages().size(), () -> log.messages().toString());
    }

    @Test
    void claimWithoutStatsIsRolledBack() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            // The claim row itself has no name, so only the second statement fails
            storage.claimed(claim(0, STEVE, null, false));
            storage.claimed(claim(1, ALEX, "Alex", false));
        }

        assertEquals(List.of("1"), rows("SELECT slot FROM airdrop_claims"));
        assertEquals(List.of(ALEX + "|Alex|1|0"), stats());
    }

    @Test
    void failedClaimIsLoggedWithEverythingNeededToRestoreIt() throws Exception {
        try (Storage storage = open()) {
            storage.claimed(claim(7, STEVE, "Steve", false));
        }

        assertEquals(List.of(), stats());
        assertEquals(1, log.messages().size(), () -> log.messages().toString());
        for (String detail : List.of("Steve", STEVE.toString(), "minecraft:diamond", "5 x", "RARE", "slot 7",
                AIRDROP.toString())) {
            assertTrue(log.messages().getFirst().contains(detail), () -> detail + " in " + log.messages());
        }
    }

    @Test
    void writesKeepTheirOrder() throws Exception {
        try (Storage storage = open()) {
            for (int i = 0; i < 50; i++) {
                UUID id = new UUID(5, i);
                storage.airdropStarted(airdrop(id));
                storage.claimed(new ClaimRecord(id, 0, STEVE, "Steve" + i, "minecraft:diamond", 1, "RARE", false, i));
                storage.airdropEnded(id, false, i);
            }
        }

        assertEquals(List.of(), log.messages());
        assertEquals(List.of("50"), rows("SELECT COUNT(*) FROM airdrops WHERE status = 'FINISHED'"));
        assertEquals(List.of(STEVE + "|Steve49|50|0"), stats());
    }

    @Test
    void statsUseTheLatestNameAndIgnoreCase() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.claimed(claim(0, STEVE, "Steve", true));
            storage.claimed(claim(1, STEVE, "Renamed", false));
        }

        try (Storage storage = open()) {
            assertEquals(Optional.of(new PlayerStats(STEVE, "Renamed", 2, 1)), get(storage.stats("rENAMED")));
            assertEquals(Optional.empty(), get(storage.stats("Steve")));
        }
    }

    @Test
    void exactNameThenLatestClaimWinsAmongSameNames() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.claimed(new ClaimRecord(AIRDROP, 0, STEVE, "Notch", "minecraft:diamond", 1, "RARE", false, 10));
            storage.claimed(new ClaimRecord(AIRDROP, 1, ALEX, "Notch", "minecraft:diamond", 1, "RARE", false, 20));
            storage.claimed(new ClaimRecord(AIRDROP, 2, HEROBRINE, "notch", "minecraft:diamond", 1, "RARE", false, 15));
        }

        try (Storage storage = open()) {
            assertEquals(ALEX, get(storage.stats("Notch")).orElseThrow().playerId());
            assertEquals(HEROBRINE, get(storage.stats("notch")).orElseThrow().playerId());
            assertEquals(ALEX, get(storage.stats("NOTCH")).orElseThrow().playerId());
        }
    }

    @Test
    void topIsSortedAndLimited() throws Exception {
        try (Storage storage = open()) {
            storage.airdropStarted(airdrop(AIRDROP));
            storage.claimed(claim(0, HEROBRINE, "Herobrine", false));
            storage.claimed(claim(1, ALEX, "Alex", false));
            storage.claimed(claim(2, STEVE, "Steve", false));
            storage.claimed(claim(3, STEVE, "Steve", false));
            UUID lucky = new UUID(1, 4);
            storage.claimed(claim(4, lucky, "Lucky", true));
        }

        try (Storage storage = open()) {
            assertEquals(List.of("Steve", "Lucky", "Alex", "Herobrine"),
                    get(storage.top(10)).stream().map(PlayerStats::playerName).toList());
            assertEquals(2, get(storage.top(2)).size());
            assertEquals(List.of(), get(storage.top(0)));
            assertEquals(List.of(), get(storage.top(-1)));
        }
    }

    @Test
    void slowDatabaseDoesNotDelayCallerAndCloseWaitsForIt() throws Exception {
        AtomicBoolean first = new AtomicBoolean(true);
        Storage storage = open(LONG, pool -> () -> {
            if (first.getAndSet(false)) {
                sleep(2000);
            }
            return pool.getConnection();
        });

        long start = System.nanoTime();
        storage.airdropStarted(airdrop(AIRDROP));
        storage.claimed(claim(0, STEVE, "Steve", false));
        CompletableFuture<List<PlayerStats>> top = storage.top(10);
        storage.stats("Steve");
        storage.airdropEnded(AIRDROP, false, 2000);
        long callerMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(callerMillis < 500, () -> "the caller waited for " + callerMillis + " ms");

        storage.close();

        assertTrue(top.isDone());
        assertEquals(List.of("FINISHED"), rows("SELECT status FROM airdrops"));
        assertEquals(List.of(STEVE + "|Steve|1|0"), stats());
        assertEquals(List.of(), log.messages());
    }

    @Test
    void writesThatDoNotFitIntoCloseTimeoutAreReported() throws Exception {
        CountDownLatch never = new CountDownLatch(1);
        Storage storage = open(Duration.ofMillis(50), pool -> () -> {
            await(never);
            return pool.getConnection();
        });
        storage.airdropStarted(airdrop(AIRDROP));
        storage.claimed(claim(7, STEVE, "Steve", false));
        CompletableFuture<List<PlayerStats>> top = storage.top(10);

        storage.close();

        assertTrue(log.messages().stream().anyMatch(message -> message.contains("slot 7")), () -> log.messages().toString());
        assertTrue(log.messages().getLast().endsWith("writes lost on shutdown: 2"), () -> log.messages().toString());
        assertThrows(CompletionException.class, () -> top.orTimeout(5, TimeUnit.SECONDS).join());
    }

    @Test
    void nothingThrowsAfterClose() throws Exception {
        Storage storage = open();
        storage.close();

        storage.close();
        storage.airdropStarted(airdrop(AIRDROP));
        storage.claimed(claim(0, STEVE, "Steve", false));
        storage.airdropEnded(AIRDROP, true, 1);

        assertEquals(3, log.messages().size());
        for (CompletableFuture<?> read : List.of(storage.stats("Steve"), storage.top(10))) {
            assertInstanceOf(IllegalStateException.class, assertThrows(CompletionException.class, read::join).getCause());
        }
    }

    @Test
    void closeLeavesNoThreads() throws Exception {
        Storage storage = open();
        storage.airdropStarted(airdrop(AIRDROP));
        get(storage.top(1));
        assertFalse(DatabaseThreads.alive().isEmpty());

        storage.close();

        DatabaseThreads.assertNone();
    }

    protected Storage open() throws SQLException {
        return Storage.open(settings(), folder, log.logger());
    }

    /** Puts something between the storage and a real pool with an up-to-date schema. */
    protected Storage open(Duration closeTimeout, Function<HikariDataSource, ConnectionSource> wrapper)
            throws SQLException {
        open().close();
        HikariDataSource pool = ConnectionPools.open(settings(), folder);
        return new Storage(new AirdropRepository(wrapper.apply(pool)), pool::close, pool.getMaximumPoolSize(),
                closeTimeout, log.logger());
    }

    protected static AirdropRecord airdrop(UUID id) {
        return new AirdropRecord(id, "arena", 0, 64, 0, 1000);
    }

    protected static <T> T get(CompletableFuture<T> future) throws Exception {
        return future.get(10, TimeUnit.SECONDS);
    }

    protected static void await(CountDownLatch latch) throws SQLException {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new SQLException(e);
        }
    }

    protected List<String> rows(String sql) throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            List<String> rows = new ArrayList<>();
            while (result.next()) {
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) {
                    columns.add(result.getString(i));
                }
                rows.add(String.join("|", columns));
            }
            return rows;
        }
    }

    protected void execute(String sql) throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private List<String> stats() throws SQLException {
        return rows("SELECT player_id, player_name, items_claimed, legendary_count FROM player_stats ORDER BY player_id");
    }

    private static ClaimRecord claim(int slot, UUID player, String name, boolean legendary) {
        return new ClaimRecord(AIRDROP, slot, player, name, "minecraft:diamond", 5, "RARE", legendary, 1500);
    }

    private static void sleep(long millis) throws SQLException {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new SQLException(e);
        }
    }
}
