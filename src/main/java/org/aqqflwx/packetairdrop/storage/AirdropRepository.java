package org.aqqflwx.packetairdrop.storage;

import lombok.RequiredArgsConstructor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** All SQL of the plugin, written so that SQLite and PostgreSQL both understand it. Blocks the calling thread. */
@RequiredArgsConstructor
final class AirdropRepository {

    private static final String RUNNING = "RUNNING";
    private static final String FINISHED = "FINISHED";
    private static final String ABORTED = "ABORTED";

    private final ConnectionSource connections;

    void insertAirdrop(AirdropRecord airdrop) throws SQLException {
        try (Connection connection = connections.getConnection();
             PreparedStatement insert = connection.prepareStatement("""
                     INSERT INTO airdrops (id, world, x, y, z, status, created_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
            insert.setString(1, airdrop.id().toString());
            insert.setString(2, airdrop.world());
            insert.setInt(3, airdrop.x());
            insert.setInt(4, airdrop.y());
            insert.setInt(5, airdrop.z());
            insert.setString(6, RUNNING);
            insert.setLong(7, airdrop.createdAt());
            insert.executeUpdate();
        }
    }

    void endAirdrop(UUID airdropId, boolean aborted, long endedAt) throws SQLException {
        try (Connection connection = connections.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE airdrops SET status = ?, finished_at = ? WHERE id = ? AND status = ?")) {
            update.setString(1, aborted ? ABORTED : FINISHED);
            update.setLong(2, endedAt);
            update.setString(3, airdropId.toString());
            update.setString(4, RUNNING);
            if (update.executeUpdate() == 0) {
                throw new SQLException("there is no running airdrop with this id");
            }
        }
    }

    /** The real end of such airdrops is unknown, so finished_at is the time when they were found. */
    int abortUnfinished(long now) throws SQLException {
        try (Connection connection = connections.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE airdrops SET status = ?, finished_at = ? WHERE status = ?")) {
            update.setString(1, ABORTED);
            update.setLong(2, now);
            update.setString(3, RUNNING);
            return update.executeUpdate();
        }
    }

    /** Returns false and changes nothing if this slot has already been claimed. */
    boolean insertClaim(ClaimRecord claim) throws SQLException {
        return connections.inTransaction(connection -> {
            if (!insertClaimRow(connection, claim)) {
                return false;
            }
            addToStats(connection, claim);
            return true;
        });
    }

    private static boolean insertClaimRow(Connection connection, ClaimRecord claim) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO airdrop_claims (airdrop_id, slot, player_id, item, amount, rarity, claimed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (airdrop_id, slot) DO NOTHING""")) {
            insert.setString(1, claim.airdropId().toString());
            insert.setInt(2, claim.slot());
            insert.setString(3, claim.playerId().toString());
            insert.setString(4, claim.item());
            insert.setInt(5, claim.amount());
            insert.setString(6, claim.rarity());
            insert.setLong(7, claim.claimedAt());
            return insert.executeUpdate() == 1;
        }
    }

    private static void addToStats(Connection connection, ClaimRecord claim) throws SQLException {
        try (PreparedStatement upsert = connection.prepareStatement("""
                INSERT INTO player_stats (player_id, player_name, items_claimed, legendary_count)
                VALUES (?, ?, 1, ?)
                ON CONFLICT (player_id) DO UPDATE SET
                    player_name     = excluded.player_name,
                    items_claimed   = player_stats.items_claimed + excluded.items_claimed,
                    legendary_count = player_stats.legendary_count + excluded.legendary_count""")) {
            upsert.setString(1, claim.playerId().toString());
            upsert.setString(2, claim.playerName());
            upsert.setInt(3, claim.legendary() ? 1 : 0);
            upsert.executeUpdate();
        }
    }

    /**
     * Several players can match: names differ only in case on offline-mode servers, or somebody took a name that its
     * previous owner had given up. The exact spelling wins, then whoever claimed something last, as the current owner.
     */
    Optional<PlayerStats> findStats(String playerName) throws SQLException {
        try (Connection connection = connections.getConnection();
             PreparedStatement select = connection.prepareStatement("""
                     SELECT player_id, player_name, items_claimed, legendary_count
                     FROM player_stats
                     WHERE LOWER(player_name) = LOWER(?)
                     ORDER BY CASE WHEN player_name = ? THEN 0 ELSE 1 END,
                              (SELECT COALESCE(MAX(claimed_at), 0) FROM airdrop_claims
                               WHERE airdrop_claims.player_id = player_stats.player_id) DESC,
                              player_id
                     LIMIT 1""")) {
            select.setString(1, playerName);
            select.setString(2, playerName);
            return readStats(select).stream().findFirst();
        }
    }

    List<PlayerStats> findTop(int limit) throws SQLException {
        try (Connection connection = connections.getConnection();
             PreparedStatement select = connection.prepareStatement("""
                     SELECT player_id, player_name, items_claimed, legendary_count
                     FROM player_stats
                     ORDER BY items_claimed DESC, legendary_count DESC, player_id
                     LIMIT ?""")) {
            // A negative limit means "no limit" in SQLite and is an error in PostgreSQL
            select.setInt(1, Math.max(0, limit));
            return readStats(select);
        }
    }

    private static List<PlayerStats> readStats(PreparedStatement select) throws SQLException {
        List<PlayerStats> stats = new ArrayList<>();
        try (ResultSet result = select.executeQuery()) {
            while (result.next()) {
                stats.add(new PlayerStats(UUID.fromString(result.getString("player_id")),
                        result.getString("player_name"), result.getInt("items_claimed"),
                        result.getInt("legendary_count")));
            }
        }
        return List.copyOf(stats);
    }
}
