package org.aqqflwx.packetairdrop.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Needs no Docker, unlike the other PostgreSQL tests. */
class UnreachableDatabaseTest {

    @Test
    void unreachablePostgresqlFailsQuicklyAndCleanly(@TempDir Path folder) throws Exception {
        StorageSettings settings = new StorageSettings(StorageType.POSTGRESQL, "127.0.0.1", closedPort(), "airdrop",
                "airdrop", "top secret", 4);

        SQLException error = assertTimeout(Duration.ofSeconds(8), () -> assertThrows(SQLException.class,
                () -> Storage.open(settings, folder, new LogCapture().logger())));

        assertTrue(error.getMessage().contains("127.0.0.1:" + settings.port()), error::getMessage);
        assertFalse(error.getMessage().contains("top secret"), error::getMessage);
        DatabaseThreads.assertNone();
    }

    private static int closedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
