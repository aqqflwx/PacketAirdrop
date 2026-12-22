package org.aqqflwx.packetairdrop.storage;

import lombok.experimental.UtilityClass;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.regex.Pattern;

/** Brings the schema up to date. The version of a migration is its position in {@link #FILES}, counted from 1. */
@UtilityClass
class Migrations {

    /** Listed by hand, because a folder inside a jar cannot be listed reliably. Never change a released file. */
    static final List<String> FILES = List.of("001_create_tables.sql");

    private static final Pattern COMMENT = Pattern.compile("--.*");

    void apply(ConnectionSource connections) throws SQLException {
        int current = connections.inTransaction(Migrations::readVersion);
        if (current > FILES.size()) {
            throw new SQLException("the schema has version " + current + ", but this plugin only knows versions up to "
                    + FILES.size() + "; update the plugin");
        }
        for (int version = current + 1; version <= FILES.size(); version++) {
            applyOne(connections, version);
        }
    }

    private int readVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                        version    INTEGER PRIMARY KEY,
                        applied_at BIGINT  NOT NULL
                    )""");
            try (ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private void applyOne(ConnectionSource connections, int version) throws SQLException {
        String file = FILES.get(version - 1);
        String script = read(file);
        try {
            connections.inTransaction(connection -> {
                execute(connection, script);
                return insertVersion(connection, version);
            });
        } catch (SQLException e) {
            throw new SQLException("migration " + file + " failed: " + e.getMessage(), e);
        }
    }

    /** The SQLite driver runs only the first statement of a script, so migrations must not have ';' inside literals. */
    private void execute(Connection connection, String script) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String sql : COMMENT.matcher(script).replaceAll("").split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
        }
    }

    private int insertVersion(Connection connection, int version) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO schema_version (version, applied_at) VALUES (?, ?)")) {
            insert.setInt(1, version);
            insert.setLong(2, System.currentTimeMillis());
            return insert.executeUpdate();
        }
    }

    private String read(String file) throws SQLException {
        try (InputStream stream = Migrations.class.getResourceAsStream("/db/" + file)) {
            if (stream == null) {
                throw new SQLException("migration " + file + " is missing from the jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("cannot read migration " + file, e);
        }
    }
}
