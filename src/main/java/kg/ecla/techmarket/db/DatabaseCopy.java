package kg.ecla.techmarket.db;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.sqlite.SQLiteConnection;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.core.DB;

/**
 * Copies whole databases with SQLite's online backup API, which the JDBC driver offers. Copying the file itself
 * would not be safe: in WAL mode the latest records are not in the .db file yet, and a file copied in the middle of
 * a write is damaged.
 */
public final class DatabaseCopy {

    private static final int ALL_PAGES = -1;
    /** Another program may be writing for a moment: a locked target is tried again for 2 seconds. */
    private static final int RETRIES = 20;
    private static final int RETRY_MILLIS = 100;

    private DatabaseCopy() {
    }

    /**
     * Gives the target the content of the source. The target is a new file or an existing database, whose whole
     * content is replaced.
     * <p>
     * All pages are read in one step, so they are one moment of the source, committed records only. They are written
     * in one SQLite transaction: if anything fails, even the power, the target keeps (or gets back) its old content.
     * SQLite looks after the target's -wal and -journal files itself.
     *
     * @throws SQLException if the target did not get the copy, for example SQLITE_BUSY when another program is using it
     */
    public static void copy(Connection source, Path target) throws SQLException {
        DB driver = source.unwrap(SQLiteConnection.class).getDatabase();
        // Unlike other JDBC calls this one does not throw: a failure is only visible in the returned code.
        int result = driver.backup("main", target.toString(), null, RETRY_MILLIS, RETRIES, ALL_PAGES);
        if (result != SQLiteErrorCode.SQLITE_OK.code) {
            throw DB.newSQLException(result, "The database was not copied");
        }
    }

    /** Copies the database to a file that is complete on its own, whatever mode the database is in. */
    public static void toSingleFile(Database source, Path target) throws SQLException {
        try (Connection c = source.getConnection()) {
            copy(c, target);
        }
        makeSingleFile(new Database(target));
    }

    /**
     * Moves everything that is still in a -wal file into the database file and leaves WAL mode, so that the file can
     * be copied or moved alone. Does nothing to a database in SQLite's normal mode.
     */
    public static void makeSingleFile(Database database) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("PRAGMA journal_mode = DELETE")) {
            ps.execute();
        }
    }
}
