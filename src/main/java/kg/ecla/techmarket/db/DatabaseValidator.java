package kg.ecla.techmarket.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import kg.ecla.techmarket.db.InvalidDatabaseException.Reason;

/**
 * Checks that a file is an undamaged and complete TechMarket database that this version can use. A new backup is
 * checked before it is saved, and a chosen backup before it may replace anything.
 */
public final class DatabaseValidator {

    /** Every SQLite file starts with these 16 bytes. SQLite itself also accepts an empty file, as an empty database. */
    private static final byte[] SQLITE_HEADER = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);

    private static final String TABLES =
            "SELECT name FROM sqlite_schema WHERE type = 'table' AND name NOT LIKE 'sqlite~_%' ESCAPE '~' ORDER BY name";
    private static final String TRIGGERS = "SELECT sql FROM sqlite_schema WHERE type = 'trigger'";

    /** What the app relies on in a table: its columns, its foreign keys and its UNIQUE rules. The ? is the table. */
    private static final List<String> TABLE_RULES = List.of(
            "SELECT name, upper(type), \"notnull\", dflt_value, pk FROM pragma_table_info(?) ORDER BY name",
            "SELECT \"from\", \"table\", \"to\", on_update, on_delete FROM pragma_foreign_key_list(?) ORDER BY 1, 2, 3",
            "SELECT group_concat(c.name || ' ' || c.coll) FROM pragma_index_list(?) i "
                    + "JOIN pragma_index_xinfo(i.name) c WHERE i.\"unique\" = 1 AND c.key = 1 GROUP BY i.name ORDER BY 1");

    private DatabaseValidator() {
    }

    /**
     * Opening a database can create or change files next to it, so give this method a private copy, never the file
     * the user chose. The rows are only read.
     *
     * @throws InvalidDatabaseException with the first problem found
     * @throws IOException              if the file cannot be read at all
     */
    public static void validate(Path file) throws InvalidDatabaseException, IOException {
        checkHeader(file);
        try (Connection c = new Database(file).getConnection()) {
            checkIntegrity(c);
            checkVersion(c);
            checkSchema(c);
            checkRecords(c);
        } catch (SQLException e) {
            throw new InvalidDatabaseException(Reason.DAMAGED, e);
        }
    }

    private static void checkHeader(Path file) throws InvalidDatabaseException, IOException {
        try (InputStream in = Files.newInputStream(file)) {
            if (!Arrays.equals(SQLITE_HEADER, in.readNBytes(SQLITE_HEADER.length))) {
                throw new InvalidDatabaseException(Reason.NOT_A_DATABASE, "no SQLite header");
            }
        }
    }

    private static void checkIntegrity(Connection c) throws InvalidDatabaseException, SQLException {
        List<String> answer = rows(c, "PRAGMA integrity_check");
        if (!answer.equals(List.of("ok"))) {
            throw new InvalidDatabaseException(Reason.DAMAGED, "integrity_check: " + answer);
        }
    }

    private static void checkVersion(Connection c) throws InvalidDatabaseException, SQLException {
        List<String> version = rows(c, "PRAGMA user_version");
        if (!version.equals(List.of(String.valueOf(Database.SCHEMA_VERSION)))) {
            throw new InvalidDatabaseException(Reason.OTHER_VERSION, "user_version " + version);
        }
    }

    /**
     * Compares the file with an empty database that this version creates in memory. Tables that TechMarket does not
     * know are harmless and stay. A trigger is not: it could change records without the app doing anything. The app's
     * own indexes and its one-account trigger may be missing, because older versions had fewer of them.
     */
    private static void checkSchema(Connection c) throws InvalidDatabaseException, SQLException {
        try (Connection expected = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            Database.createSchema(expected);

            List<String> tables = rows(expected, TABLES);
            List<String> missing = new ArrayList<>(tables);
            missing.removeAll(rows(c, TABLES));
            if (!missing.isEmpty()) {
                throw new InvalidDatabaseException(Reason.MISSING_TABLES, missing.toString());
            }
            for (String table : tables) {
                for (String rule : TABLE_RULES) {
                    List<String> wanted = rows(expected, rule, table);
                    List<String> found = rows(c, rule, table);
                    if (!wanted.equals(found)) {
                        throw new InvalidDatabaseException(Reason.DIFFERENT_TABLES,
                                table + " has " + found + " instead of " + wanted);
                    }
                }
            }
            List<String> triggers = rows(c, TRIGGERS);
            triggers.removeAll(rows(expected, TRIGGERS));
            if (!triggers.isEmpty()) {
                throw new InvalidDatabaseException(Reason.UNKNOWN_TRIGGER, triggers.toString());
            }
        }
    }

    /** integrity_check does not look at foreign keys, and without an account nobody could sign in any more. */
    private static void checkRecords(Connection c) throws InvalidDatabaseException, SQLException {
        List<String> broken = rows(c, "PRAGMA foreign_key_check");
        if (!broken.isEmpty()) {
            throw new InvalidDatabaseException(Reason.BROKEN_REFERENCES, broken.size() + " records");
        }
        if (rows(c, "SELECT id FROM users LIMIT 1").isEmpty()) {
            throw new InvalidDatabaseException(Reason.NO_ACCOUNT, "users is empty");
        }
    }

    /** One text per row, with the columns separated by "|". */
    private static List<String> rows(Connection c, String sql, String... values) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                ps.setString(i + 1, values[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                int columns = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    List<String> row = new ArrayList<>();
                    for (int i = 1; i <= columns; i++) {
                        row.add(rs.getString(i));
                    }
                    rows.add(String.join("|", row));
                }
            }
        }
        return rows;
    }
}
