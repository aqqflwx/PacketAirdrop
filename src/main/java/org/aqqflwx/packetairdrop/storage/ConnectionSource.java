package org.aqqflwx.packetairdrop.storage;

import java.sql.Connection;
import java.sql.SQLException;

/** The only thing the rest of the package needs from a pool. */
@FunctionalInterface
interface ConnectionSource {

    Connection getConnection() throws SQLException;

    /** Commits if the work succeeds, otherwise rolls everything back. */
    default <T> T inTransaction(Work<T> work) throws SQLException {
        // The pool turns auto-commit back on when the connection is returned
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        }
    }

    private static void rollback(Connection connection, Exception cause) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            cause.addSuppressed(e);
        }
    }

    @FunctionalInterface
    interface Work<T> {
        T run(Connection connection) throws SQLException;
    }
}
