package kg.ecla.techmarket.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import kg.ecla.techmarket.util.Messages;

/**
 * Owns the SQLite file location, hands out connections and creates the schema.
 * The database lives in the user's home directory, never in the install directory.
 */
public final class Database {

    /**
     * SQLite's {@code user_version} in the databases of this version. No version has changed a table so far, so it is
     * still SQLite's default, 0, and existing databases need no change. The first version that changes a table must
     * raise it and write it to the database: then older versions refuse backups they cannot use.
     */
    static final int SCHEMA_VERSION = 0;

    /** How often a thread that waits for open connections looks at them again. */
    private static final long CHECK_MILLIS = 20;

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

    /** Work that needs the database for itself, see {@link #exclusively}. */
    @FunctionalInterface
    public interface ExclusiveWork<T> {
        T run() throws SQLException, IOException;
    }

    private final Path file;
    private final String url;
    /** The connections handed out and not closed yet; also the lock for {@link #exclusiveThread}. */
    private final Set<Connection> openConnections = new HashSet<>();
    /** The thread that has the database for itself now, or null. */
    private Thread exclusiveThread;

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
     *
     * @throws SQLException also while another thread has the database for itself, see {@link #exclusively}
     */
    public Connection getConnection() throws SQLException {
        // Checking, opening and remembering are one step, so no connection can slip into the exclusive work.
        synchronized (openConnections) {
            if (exclusiveThread != null && exclusiveThread != Thread.currentThread()) {
                throw new SQLiteException("The database is being replaced", SQLiteErrorCode.SQLITE_BUSY);
            }
            forgetClosedConnections();
            Connection connection = open();
            openConnections.add(connection);
            return connection;
        }
    }

    /**
     * Runs the work while no other thread of the app uses the database. Other threads get an error instead of a new
     * connection, and the connections they already have get {@code patience} to finish and close; none is cut off.
     * The work itself may open connections. Other programs are not affected: SQLite's file locks handle those.
     *
     * @throws SQLException SQLITE_BUSY if a connection is still open after {@code patience}; the work did not start
     */
    public <T> T exclusively(Duration patience, ExclusiveWork<T> work) throws SQLException, IOException {
        synchronized (openConnections) {
            if (exclusiveThread != null) {
                throw new SQLiteException("The database is already being replaced", SQLiteErrorCode.SQLITE_BUSY);
            }
            exclusiveThread = Thread.currentThread();
        }
        try {
            awaitClosedConnections(patience);
            return work.run();
        } finally {
            synchronized (openConnections) {
                exclusiveThread = null;
            }
        }
    }

    private void awaitClosedConnections(Duration patience) throws SQLException {
        long deadline = System.nanoTime() + patience.toNanos();
        synchronized (openConnections) {
            forgetClosedConnections();
            while (!openConnections.isEmpty()) {
                if (System.nanoTime() - deadline >= 0) {
                    throw new SQLiteException("A connection is still open", SQLiteErrorCode.SQLITE_BUSY);
                }
                try {
                    openConnections.wait(CHECK_MILLIS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Interrupted while waiting for open connections", e);
                }
                forgetClosedConnections();
            }
        }
    }

    private void forgetClosedConnections() throws SQLException {
        for (Connection connection : List.copyOf(openConnections)) {
            if (connection.isClosed()) {
                openConnections.remove(connection);
            }
        }
    }

    private Connection open() throws SQLException {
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
            throw new DataAccessException(Messages.get("db.folder", file.getParent()), e);
        }
        try (Connection c = getConnection()) {
            createSchema(c);
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.schema"), e);
        }
    }

    /** The DDL is fixed text, but it still goes through PreparedStatement like every other SQL statement. */
    static void createSchema(Connection connection) throws SQLException {
        for (String ddl : SCHEMA) {
            try (PreparedStatement ps = connection.prepareStatement(ddl)) {
                ps.execute();
            }
        }
    }
}
