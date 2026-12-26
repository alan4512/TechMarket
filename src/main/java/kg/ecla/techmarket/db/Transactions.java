package kg.ecla.techmarket.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Runs several SQL statements as one SQLite transaction: either all of them take effect, or none.
 * <p>
 * The transaction starts with BEGIN IMMEDIATE, which takes SQLite's write lock before the first statement.
 * Another connection that wants to write at the same moment (another thread, or another copy of the app)
 * waits for the lock and then sees the committed result. So a check made inside the transaction, for example
 * "there is enough stock", stays true until COMMIT. Any exception rolls everything back.
 */
public final class Transactions {

    /** The statements of one transaction. They must use the connection they are given. */
    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private Transactions() {
    }

    /**
     * @return what {@code work} returned, after COMMIT
     * @throws SQLException     if SQLite fails; the transaction is rolled back first
     * @throws RuntimeException thrown by {@code work}, for example a rule that refuses the change; rolled back first
     */
    public static <T> T immediate(Connection connection, Work<T> work) throws SQLException {
        return run(connection, "BEGIN IMMEDIATE", work);
    }

    /**
     * Runs several reads as one snapshot: a plain (deferred) BEGIN takes SQLite's shared lock at the first SELECT
     * and keeps it until COMMIT, so no other connection can commit a change between the reads. It takes no write
     * lock; a writer waits for the reads to end (up to the busy timeout).
     */
    public static <T> T read(Connection connection, Work<T> work) throws SQLException {
        return run(connection, "BEGIN", work);
    }

    private static <T> T run(Connection connection, String begin, Work<T> work) throws SQLException {
        execute(connection, begin);
        try {
            T result = work.run(connection);
            execute(connection, "COMMIT");
            return result;
        } catch (RuntimeException | SQLException e) {
            rollback(connection, e);
            throw e;
        }
    }

    /** BEGIN, COMMIT and ROLLBACK are fixed text, but they go through PreparedStatement like all other SQL. */
    private static void execute(Connection connection, String sql) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.execute();
        }
    }

    /** Undoes the open transaction; a failure here is attached to the original error instead of hiding it. */
    private static void rollback(Connection connection, Exception cause) {
        try {
            execute(connection, "ROLLBACK");
        } catch (SQLException e) {
            cause.addSuppressed(e);
        }
    }
}
