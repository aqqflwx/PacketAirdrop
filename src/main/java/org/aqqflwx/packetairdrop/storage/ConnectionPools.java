package org.aqqflwx.packetairdrop.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.experimental.UtilityClass;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** The only place that knows how the two databases differ. */
@UtilityClass
class ConnectionPools {

    /** Prefix of all thread names, so that they are easy to find in a thread dump. */
    static final String NAME = "PacketAirdrop-DB";

    private static final int BUSY_TIMEOUT_MILLIS = 3_000;
    private static final int POOL_WAIT_MILLIS = 5_000;
    private static final int CONNECT_TIMEOUT_SECONDS = 3;
    /** Without it a broken network would block a thread for as long as the OS allows. */
    private static final int SOCKET_TIMEOUT_SECONDS = 10;

    /** Checks the first connection right away and throws various runtime exceptions if it fails. */
    HikariDataSource open(StorageSettings settings, Path dataFolder) {
        HikariConfig config = switch (settings.type()) {
            case SQLITE -> sqlite(databaseFile(dataFolder));
            case POSTGRESQL -> postgresql(settings);
        };
        config.setPoolName(NAME);
        config.setConnectionTimeout(POOL_WAIT_MILLIS);
        return new HikariDataSource(config);
    }

    /** Has no password in it. */
    String describe(StorageSettings settings, Path dataFolder) {
        return switch (settings.type()) {
            case SQLITE -> "SQLite database " + databaseFile(dataFolder);
            case POSTGRESQL -> "PostgreSQL database " + settings.database() + " at " + settings.host() + ":"
                    + settings.port() + " as user " + settings.username();
        };
    }

    private Path databaseFile(Path dataFolder) {
        return dataFolder.resolve("airdrops.db");
    }

    private HikariConfig sqlite(Path file) {
        HikariConfig config = new HikariConfig();
        // DriverManager does not see drivers from other class loaders, so the class is always given explicitly
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl("jdbc:sqlite:" + file);
        // SQLite has one writer at a time: a second connection would only get "database is locked"
        config.setMaximumPoolSize(1);
        config.setMaxLifetime(0);
        config.addDataSourceProperty("journal_mode", "WAL");
        config.addDataSourceProperty("foreign_keys", "true");
        config.addDataSourceProperty("busy_timeout", String.valueOf(BUSY_TIMEOUT_MILLIS));
        return config;
    }

    private HikariConfig postgresql(StorageSettings settings) {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName("org.postgresql.Driver");
        config.setJdbcUrl("jdbc:postgresql://" + settings.host() + ":" + settings.port() + "/"
                + URLEncoder.encode(settings.database(), StandardCharsets.UTF_8));
        config.setUsername(settings.username());
        config.setPassword(settings.password());
        config.setMaximumPoolSize(settings.poolSize());
        config.addDataSourceProperty("connectTimeout", String.valueOf(CONNECT_TIMEOUT_SECONDS));
        config.addDataSourceProperty("socketTimeout", String.valueOf(SOCKET_TIMEOUT_SECONDS));
        config.addDataSourceProperty("tcpKeepAlive", "true");
        config.addDataSourceProperty("ApplicationName", "PacketAirdrop");
        return config;
    }
}
