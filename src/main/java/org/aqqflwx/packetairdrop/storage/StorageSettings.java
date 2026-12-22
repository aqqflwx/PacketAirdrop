package org.aqqflwx.packetairdrop.storage;

import org.jetbrains.annotations.NotNull;

/** Everything except the type matters only for PostgreSQL. */
public record StorageSettings(@NotNull StorageType type, @NotNull String host, int port, @NotNull String database,
                              @NotNull String username, @NotNull String password, int poolSize) {

    /** The generated version would put the password into logs. */
    @Override
    public @NotNull String toString() {
        return "StorageSettings[type=" + type + ", host=" + host + ", port=" + port + ", database=" + database
                + ", username=" + username + ", password=***, poolSize=" + poolSize + "]";
    }
}
