package kg.ecla.techmarket.db;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads everything in a temporary test database, so that backup and restore tests can compare whole databases, and
 * damages database files on purpose.
 */
public final class DatabaseContent {

    private static final List<String> ALL_ROWS = List.of(
            "SELECT 'users', * FROM users ORDER BY id",
            "SELECT 'categories', * FROM categories ORDER BY id",
            "SELECT 'products', * FROM products ORDER BY id",
            "SELECT 'customers', * FROM customers ORDER BY id",
            "SELECT 'orders', * FROM orders ORDER BY id",
            "SELECT 'order_items', * FROM order_items ORDER BY id",
            "SELECT 'last id', name, seq FROM sqlite_sequence ORDER BY name");

    private DatabaseContent() {
    }

    /** Every row of every table, as "table|column|column…". */
    public static List<String> rows(Path file) throws SQLException {
        List<String> all = new ArrayList<>();
        try (Connection c = open(file)) {
            for (String sql : ALL_ROWS) {
                all.addAll(query(c, sql));
            }
        }
        return all;
    }

    /** Every table, index and trigger with its definition. */
    public static List<String> schema(Path file) throws SQLException {
        return query(file, "SELECT type, name, tbl_name, sql FROM sqlite_schema ORDER BY type, name");
    }

    public static List<String> query(Path file, String sql, Object... values) throws SQLException {
        try (Connection c = open(file)) {
            return query(c, sql, values);
        }
    }

    public static List<String> query(Connection c, String sql, Object... values) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, values);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    List<String> row = new ArrayList<>();
                    for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                        row.add(rs.getString(i));
                    }
                    rows.add(String.join("|", row));
                }
            }
        }
        return rows;
    }

    /** Changes a database the way any other program could, without foreign keys. */
    public static void execute(Path file, String sql, Object... values) throws SQLException {
        try (Connection c = open(file)) {
            execute(c, sql, values);
        }
    }

    public static void execute(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, values);
            ps.execute();
        }
    }

    /** Like another program: a plain connection that the app's {@link Database} does not know about. */
    public static Connection open(Path file) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file);
    }

    /** Fills the first page of a table with nonsense, as a bad sector or a broken download would. */
    public static void damageTable(Path file, String table) throws SQLException, IOException {
        byte[] nonsense = new byte[512];
        Arrays.fill(nonsense, (byte) 0x5A);
        overwritePage(file, table, nonsense);
    }

    /** Makes an index empty although its table has rows. The file still opens and every table can be read. */
    public static void emptyIndex(Path file, String index) throws SQLException, IOException {
        // The header of an index page without entries: type 10, no free block, 0 cells, content starts at 4096.
        overwritePage(file, index, new byte[] {0x0A, 0, 0, 0, 0, 0x10, 0, 0});
    }

    private static void overwritePage(Path file, String name, byte[] bytes) throws SQLException, IOException {
        long page = Long.parseLong(query(file, "SELECT rootpage FROM sqlite_schema WHERE name = ?", name).get(0));
        long pageSize = Long.parseLong(query(file, "PRAGMA page_size").get(0));
        try (RandomAccessFile raw = new RandomAccessFile(file.toFile(), "rw")) {
            raw.seek((page - 1) * pageSize);
            raw.write(bytes);
        }
    }

    private static void bind(PreparedStatement ps, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            ps.setObject(i + 1, values[i]);
        }
    }
}
