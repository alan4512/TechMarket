package kg.ecla.techmarket.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/**
 * Owns the SQLite file location, hands out connections and creates the schema.
 * The database lives in the user's home directory, never in the install directory.
 */
public final class Database {

    private static final List<String> SCHEMA = List.of(
            """
            CREATE TABLE IF NOT EXISTS users (
                id            INTEGER PRIMARY KEY AUTOINCREMENT,
                username      TEXT NOT NULL UNIQUE COLLATE NOCASE,
                password_hash TEXT NOT NULL,
                password_salt TEXT NOT NULL,
                iterations    INTEGER NOT NULL,
                key_salt      TEXT NOT NULL,
                created_at    TEXT NOT NULL
            )""",
            // TechMarket has one administrator account. Once a row exists, SQLite itself refuses every further
            // INSERT into users, whatever code or tool sends it. Rows that already exist are not touched.
            """
            CREATE TRIGGER IF NOT EXISTS users_single_admin
            BEFORE INSERT ON users
            WHEN EXISTS (SELECT 1 FROM users)
            BEGIN
                SELECT RAISE(ABORT, 'An administrator account already exists. Registration is disabled.');
            END""",
            """
            CREATE TABLE IF NOT EXISTS categories (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                name        TEXT NOT NULL UNIQUE COLLATE NOCASE,
                description TEXT
            )""",
            """
            CREATE TABLE IF NOT EXISTS products (
                id                  INTEGER PRIMARY KEY AUTOINCREMENT,
                name                TEXT NOT NULL,
                sku                 TEXT UNIQUE,
                category_id         INTEGER NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
                price               REAL NOT NULL CHECK (price >= 0),
                quantity            INTEGER NOT NULL DEFAULT 0 CHECK (quantity >= 0),
                low_stock_threshold INTEGER NOT NULL DEFAULT 5 CHECK (low_stock_threshold >= 0),
                created_at          TEXT NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS customers (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                name       TEXT NOT NULL,
                email      TEXT,
                phone_enc  TEXT,
                address_enc TEXT,
                created_at TEXT NOT NULL
            )""",
            """
            CREATE TABLE IF NOT EXISTS orders (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL REFERENCES customers(id) ON DELETE RESTRICT,
                order_date  TEXT NOT NULL,
                total       REAL NOT NULL CHECK (total >= 0),
                status      TEXT NOT NULL DEFAULT 'COMPLETED'
                            CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED'))
            )""",
            """
            CREATE TABLE IF NOT EXISTS order_items (
                id         INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id   INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
                product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE RESTRICT,
                quantity   INTEGER NOT NULL CHECK (quantity > 0),
                unit_price REAL NOT NULL CHECK (unit_price >= 0)
            )""",
            "CREATE INDEX IF NOT EXISTS idx_products_category ON products(category_id)",
            "CREATE INDEX IF NOT EXISTS idx_orders_customer ON orders(customer_id)",
            "CREATE INDEX IF NOT EXISTS idx_orders_date ON orders(order_date)",
            "CREATE INDEX IF NOT EXISTS idx_items_order ON order_items(order_id)",
            "CREATE INDEX IF NOT EXISTS idx_items_product ON order_items(product_id)");

    private final Path file;
    private final String url;

    public Database(Path file) {
        this.file = file.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.file;
    }

    /**
     * Default location: {@code <user home>/.techmarket/techmarket.db}.
     * Can be overridden with {@code -Dtechmarket.db=<file>} (used for testing with a scratch database).
     */
    public static Path defaultPath() {
        String override = System.getProperty("techmarket.db");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        return Path.of(System.getProperty("user.home"), ".techmarket", "techmarket.db");
    }

    public Path file() {
        return file;
    }

    /**
     * Opens a connection with foreign-key enforcement switched on (SQLite has it off by default)
     * and the custom {@code unicode_lower()} SQL function registered.
     */
    public Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (PreparedStatement ps = connection.prepareStatement("PRAGMA foreign_keys = ON")) {
            ps.execute();
            SqlFunctions.register(connection);
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
        return connection;
    }

    /**
     * Creates the data folder and the tables, indexes and trigger that do not exist yet.
     * Existing rows are never changed, so this is also how an older database gets the one-account trigger.
     */
    public void initSchema() {
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            throw new DataAccessException("Cannot create data folder " + file.getParent(), e);
        }
        // The DDL is fixed text, but it still goes through PreparedStatement like every other SQL statement.
        try (Connection c = getConnection()) {
            for (String ddl : SCHEMA) {
                try (PreparedStatement ps = c.prepareStatement(ddl)) {
                    ps.execute();
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot initialise database schema", e);
        }
    }
}
