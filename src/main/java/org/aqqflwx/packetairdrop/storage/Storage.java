package org.aqqflwx.packetairdrop.storage;

import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps the history of airdrops and player statistics. After {@link #open} no method except {@link #close} waits for the
 * database. Futures complete on a database thread, or on the closing thread if the storage is closed too early.
 */
public final class Storage implements AutoCloseable {

    private static final Duration CLOSE_TIMEOUT = Duration.ofSeconds(5);

    private final AirdropRepository repository;
    private final Runnable closePool;
    private final Duration closeTimeout;
    private final Logger logger;

    /** A single thread: a claim must be written after the airdrop it refers to. */
    private final ExecutorService writer;
    /** The same as the writer if there is no connection to spare. */
    private final ExecutorService reader;
    /** Whoever removes a write from here is the one to report its result. */
    private final Queue<Write> unfinishedWrites = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    Storage(AirdropRepository repository, Runnable closePool, int connections, Duration closeTimeout, Logger logger) {
        this.repository = repository;
        this.closePool = closePool;
        this.closeTimeout = closeTimeout;
        this.logger = logger;
        writer = Executors.newSingleThreadExecutor(threads("writer"));
        reader = connections == 1 ? writer : Executors.newFixedThreadPool(connections - 1, threads("reader"));
    }

    private static ThreadFactory threads(String role) {
        return Thread.ofPlatform().daemon().name(ConnectionPools.NAME + "-" + role + "-", 1).factory();
    }

    /**
     * Connects, updates the schema and marks airdrops that the previous run did not finish as aborted. Blocks.
     *
     * @throws SQLException if the database cannot be used for any reason; nothing is left open then
     */
    public static @NotNull Storage open(@NotNull StorageSettings settings, @NotNull Path dataFolder,
                                        @NotNull Logger logger) throws SQLException {
        String database = ConnectionPools.describe(settings, dataFolder);
        HikariDataSource pool;
        try {
            Files.createDirectories(dataFolder);
            pool = ConnectionPools.open(settings, dataFolder);
        } catch (IOException | RuntimeException e) {
            throw new SQLException("Cannot open " + database + ": " + e.getMessage(), e);
        }
        try {
            Migrations.apply(pool::getConnection);
            AirdropRepository repository = new AirdropRepository(pool::getConnection);
            int aborted = repository.abortUnfinished(System.currentTimeMillis());
            if (aborted > 0) {
                logger.info("Airdrops not finished before the restart and now marked as aborted: " + aborted);
            }
            return new Storage(repository, pool::close, pool.getMaximumPoolSize(), CLOSE_TIMEOUT, logger);
        } catch (SQLException | RuntimeException e) {
            pool.close();
            throw new SQLException("Cannot prepare " + database + ": " + e.getMessage(), e);
        }
    }

    public void airdropStarted(@NotNull AirdropRecord airdrop) {
        write("start of airdrop " + airdrop.id() + " in " + airdrop.world() + " at [" + airdrop.x() + " " + airdrop.y()
                + " " + airdrop.z() + "]", () -> repository.insertAirdrop(airdrop));
    }

    public void airdropEnded(@NotNull UUID airdropId, boolean aborted, long endedAt) {
        write((aborted ? "abort" : "end") + " of airdrop " + airdropId,
                () -> repository.endAirdrop(airdropId, aborted, endedAt));
    }

    public void claimed(@NotNull ClaimRecord claim) {
        String description = "claim of " + claim.amount() + " x " + claim.item() + " (" + claim.rarity() + ") by "
                + claim.playerName() + " (" + claim.playerId() + ") from slot " + claim.slot() + " of airdrop "
                + claim.airdropId() + " at " + Instant.ofEpochMilli(claim.claimedAt());
        write(description, () -> {
            if (!repository.insertClaim(claim)) {
                logger.warning("Ignored, this slot has already been claimed: " + description);
            }
        });
    }

    /**
     * Finds a player by the last known name, ignoring case. Fails with {@link SQLException} if the database does, or with
     * {@link IllegalStateException} if the storage is closed.
     */
    public @NotNull CompletableFuture<Optional<PlayerStats>> stats(@NotNull String playerName) {
        return read(() -> repository.findStats(playerName));
    }

    /** Players with the most claimed items first. Fails in the same way as {@link #stats}. */
    public @NotNull CompletableFuture<@Unmodifiable List<PlayerStats>> top(int limit) {
        return read(() -> repository.findTop(limit));
    }

    /** Waits for queued writes for a few seconds, logs those that did not make it, and closes the pool. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        writer.shutdown();
        reader.shutdown();
        awaitWrites();
        // Before the interrupt: otherwise the running write could report itself and not be counted
        reportLostWrites();
        cancelReads(reader.shutdownNow());
        cancelReads(writer.shutdownNow());
        closePool.run();
    }

    private void awaitWrites() {
        try {
            // The result does not matter: whatever is left in the queue gets reported
            writer.awaitTermination(closeTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void reportLostWrites() {
        int lost = 0;
        for (Write write : unfinishedWrites) {
            if (unfinishedWrites.remove(write)) {
                lost++;
                logger.severe("Possibly not saved: " + write.description);
            }
        }
        if (lost > 0) {
            logger.severe("The database was too slow, writes lost on shutdown: " + lost);
        }
    }

    private static void cancelReads(List<Runnable> tasks) {
        for (Runnable task : tasks) {
            if (task instanceof Read<?> read) {
                read.future.completeExceptionally(closedException());
            }
        }
    }

    private static IllegalStateException closedException() {
        return new IllegalStateException("The storage is closed");
    }

    private void write(String description, SqlAction action) {
        Write write = new Write(description, action);
        unfinishedWrites.add(write);
        try {
            writer.execute(write);
        } catch (RejectedExecutionException e) {
            if (unfinishedWrites.remove(write)) {
                logger.severe("Not saved, the storage is closed: " + description);
            }
        }
    }

    private <T> CompletableFuture<T> read(SqlQuery<T> query) {
        Read<T> read = new Read<>(query);
        try {
            reader.execute(read);
        } catch (RejectedExecutionException e) {
            read.future.completeExceptionally(closedException());
        }
        return read.future;
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }

    @FunctionalInterface
    private interface SqlQuery<T> {
        T run() throws SQLException;
    }

    /** Not a record: two equal writes are still different writes. */
    @RequiredArgsConstructor
    private final class Write implements Runnable {

        private final String description;
        private final SqlAction action;

        @Override
        public void run() {
            try {
                action.run();
                unfinishedWrites.remove(this);
            } catch (SQLException | RuntimeException e) {
                // Otherwise close() has already reported it
                if (unfinishedWrites.remove(this)) {
                    logger.log(Level.SEVERE, "Not saved: " + description, e);
                }
            }
        }
    }

    @RequiredArgsConstructor
    private static final class Read<T> implements Runnable {

        private final SqlQuery<T> query;
        private final CompletableFuture<T> future = new CompletableFuture<>();

        @Override
        public void run() {
            try {
                future.complete(query.run());
            } catch (SQLException | RuntimeException e) {
                future.completeExceptionally(e);
            }
        }
    }
}
