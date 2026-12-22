package org.aqqflwx.packetairdrop.storage;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteStorageTest extends StorageContract {

    @Override
    protected StorageSettings settings() {
        return new StorageSettings(StorageType.SQLITE, "", 0, "", "", "", 4);
    }

    @Override
    protected Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("airdrops.db"));
    }

    @Test
    void usesWriteAheadLog() throws Exception {
        open().close();

        assertEquals(List.of("wal"), rows("PRAGMA journal_mode"));
    }

    @Test
    void createsMissingFolder() throws Exception {
        Path missing = folder.resolve("plugins").resolve("PacketAirdrop");

        Storage.open(settings(), missing, log.logger()).close();

        assertTrue(Files.exists(missing.resolve("airdrops.db")));
    }

    @Test
    void brokenFileIsReportedAndReleased() throws Exception {
        Path file = Files.writeString(folder.resolve("airdrops.db"), "this is not a database".repeat(100));

        SQLException error = assertThrows(SQLException.class, this::open);

        assertTrue(error.getMessage().contains(file.toString()), error::getMessage);
        DatabaseThreads.assertNone();
        // Windows would refuse to delete a file that is still open
        Files.delete(file);
    }
}
