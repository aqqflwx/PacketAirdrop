package org.aqqflwx.packetairdrop.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class PostgresStorageIT extends StorageContract {

    /** The same image as in compose.yml. */
    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @BeforeEach
    void emptyDatabase() throws SQLException {
        execute("DROP SCHEMA public CASCADE");
        execute("CREATE SCHEMA public");
    }

    @Override
    protected StorageSettings settings() {
        return settings(POSTGRES.getPassword(), 3);
    }

    private static StorageSettings settings(String password, int poolSize) {
        return new StorageSettings(StorageType.POSTGRESQL, POSTGRES.getHost(),
                POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT), POSTGRES.getDatabaseName(),
                POSTGRES.getUsername(), password, poolSize);
    }

    @Override
    protected Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @Test
    void readsDoNotWaitForSlowWriter() throws Exception {
        CountDownLatch released = new CountDownLatch(1);
        try (Storage storage = open(Duration.ofSeconds(10), pool -> () -> {
            if (Thread.currentThread().getName().contains("writer")) {
                await(released);
            }
            return pool.getConnection();
        })) {
            storage.airdropStarted(airdrop(new UUID(0, 1)));
            try {
                assertEquals(List.of(), get(storage.top(10)));
            } finally {
                released.countDown();
            }
        }
        assertEquals(List.of("1"), rows("SELECT COUNT(*) FROM airdrops"));
    }

    @Test
    void worksWithSingleConnection() throws Exception {
        try (Storage storage = Storage.open(settings(POSTGRES.getPassword(), 1), folder, log.logger())) {
            storage.airdropStarted(airdrop(new UUID(0, 1)));
            assertEquals(List.of(), get(storage.top(10)));
        }
        assertEquals(List.of("1"), rows("SELECT COUNT(*) FROM airdrops"));
    }

    @Test
    void wrongPasswordIsReportedWithoutThePassword() throws Exception {
        SQLException error = assertThrows(SQLException.class,
                () -> Storage.open(settings("top secret", 3), folder, log.logger()));

        assertTrue(error.getMessage().startsWith("Cannot open PostgreSQL database"), error::getMessage);
        assertTrue(!error.getMessage().contains("top secret"), error::getMessage);
        DatabaseThreads.assertNone();
    }
}
