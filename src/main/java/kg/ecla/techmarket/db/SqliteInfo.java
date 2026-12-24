package kg.ecla.techmarket.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Small helper used by the start window to prove the SQLite JDBC driver is loaded. */
public final class SqliteInfo {

    private SqliteInfo() {
    }

    /** Returns the native SQLite engine version, using a throw-away in-memory connection. */
    public static String engineVersion() throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT sqlite_version()")) {
            return rs.next() ? rs.getString(1) : "unknown";
        }
    }
}
