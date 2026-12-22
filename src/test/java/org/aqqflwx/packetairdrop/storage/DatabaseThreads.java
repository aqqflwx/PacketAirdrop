package org.aqqflwx.packetairdrop.storage;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Finds threads of the storage, its pool and connection attempts of the PostgreSQL driver. */
final class DatabaseThreads {

    private DatabaseThreads() {
    }

    static List<String> alive() {
        return Thread.getAllStackTraces().keySet().stream()
                .map(Thread::getName)
                .filter(name -> name.startsWith(ConnectionPools.NAME) || name.contains("JDBC driver connection"))
                .toList();
    }

    /** A thread needs a moment to end after its executor has been shut down. */
    static void assertNone() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!alive().isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertEquals(List.of(), alive());
    }
}
