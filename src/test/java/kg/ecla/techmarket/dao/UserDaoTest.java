package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.service.AuthService;
import kg.ecla.techmarket.util.Messages;

/** The one-account rule in the DAO (transaction) and in SQLite itself (trigger). */
class UserDaoTest {

    private static final int THREADS = 8;
    private static final String COLUMNS = "(username, password_hash, password_salt, iterations, key_salt, created_at)";

    @TempDir Path tempDir;
    private Database database;
    private UserDao dao;
    private ExecutorService pool;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("users.db"));
        database.initSchema();
        dao = new UserDao(database);
        pool = Executors.newFixedThreadPool(THREADS);
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
    }

    private static User user(String name) {
        return new User(0, name, new byte[32], PasswordUtil.newSalt(), 1000, PasswordUtil.newSalt(), "2026-12-25");
    }

    /** One row of users exactly as stored, to show that a refused attempt changed nothing. */
    private List<String> rows() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT id, username, password_hash, password_salt, "
                     + "iterations, key_salt, created_at FROM users ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StringBuilder row = new StringBuilder();
                for (int column = 1; column <= 7; column++) {
                    row.append(rs.getString(column)).append('|');
                }
                rows.add(row.toString());
            }
        }
        return rows;
    }

    private boolean triggerExists() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name = 'users_single_admin'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        }
    }

    /** Sends SQL the way any other program could, with the given values for its ? placeholders. */
    private void executeDirectly(String sql, Object... values) throws SQLException {
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            ps.executeUpdate();
        }
    }

    /** Runs the same action in THREADS threads that all start at the same moment; returns how each one ended. */
    private List<String> atTheSameTime(Callable<String> action) throws Exception {
        CyclicBarrier start = new CyclicBarrier(THREADS);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return action.call();
            }));
        }
        List<String> outcomes = new ArrayList<>();
        for (Future<String> future : futures) {
            outcomes.add(future.get(30, TimeUnit.SECONDS));
        }
        return outcomes;
    }

    @Test
    void theFirstAccountIsInsertedIntoAnEmptyTable() {
        assertFalse(dao.anyUserExists());
        assertEquals(0, dao.countUsers());
        long id = dao.insertFirstUser(user("admin"));
        assertTrue(id > 0);
        assertTrue(dao.anyUserExists());
        assertEquals(1, dao.countUsers());
        assertEquals(id, dao.findByUsername("admin").orElseThrow().id());
    }

    @Test
    void aSecondAccountIsRefusedAndTheFirstIsNotChanged() throws Exception {
        dao.insertFirstUser(user("admin"));
        List<String> before = rows();
        assertThrows(UserDao.RegistrationClosedException.class, () -> dao.insertFirstUser(user("clerk")));
        assertThrows(UserDao.RegistrationClosedException.class, () -> dao.insertFirstUser(user("admin")));
        assertEquals(before, rows());
        assertTrue(dao.findByUsername("clerk").isEmpty());
    }

    @Test
    void sqliteRefusesASecondAccountWhateverTheInsertLooksLike() throws Exception {
        dao.insertFirstUser(user("admin"));
        List<String> before = rows();
        String values = "VALUES (?, 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', '2026-12-25')";
        List<String> attempts = List.of(
                "INSERT INTO users " + COLUMNS + " " + values,
                "INSERT OR IGNORE INTO users " + COLUMNS + " " + values,
                // REPLACE with the existing name would swap the administrator's password if it got through.
                "INSERT OR REPLACE INTO users " + COLUMNS + " " + values,
                "REPLACE INTO users " + COLUMNS + " " + values,
                // A copy of the administrator's row (same password) under another name.
                "INSERT INTO users " + COLUMNS + " SELECT ?, password_hash, password_salt, iterations, key_salt, "
                        + "created_at FROM users");
        for (String sql : attempts) {
            for (String name : List.of("clerk", "admin")) {
                SQLException e = assertThrows(SQLException.class, () -> executeDirectly(sql, name), sql);
                assertTrue(e.getMessage().contains(Messages.get(AuthService.REGISTRATION_CLOSED)), e.getMessage());
            }
        }
        assertEquals(before, rows(), "the administrator's row is unchanged and no row was added");
    }

    @Test
    void oneStatementCannotInsertTwoAccountsIntoAnEmptyTable() throws Exception {
        String twoRows = "INSERT INTO users " + COLUMNS + " VALUES "
                + "('admin', 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', '2026-12-25'), "
                + "('clerk', 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', '2026-12-25')";
        assertThrows(SQLException.class, () -> executeDirectly(twoRows));
        assertEquals(0, dao.countUsers(), "the whole statement is undone, so the table is still empty");
        dao.insertFirstUser(user("admin"));
        assertEquals(1, dao.countUsers());
    }

    @Test
    void theTriggerIsCreatedAgainAtTheNextStartIfItWasRemoved() throws Exception {
        assertTrue(triggerExists());
        dao.insertFirstUser(user("admin"));
        executeDirectly("DROP TRIGGER users_single_admin");
        assertFalse(triggerExists());

        database.initSchema(); // what the app does at every start
        assertTrue(triggerExists());
        assertThrows(SQLException.class, () -> executeDirectly("INSERT INTO users " + COLUMNS
                + " VALUES ('clerk', 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', '2026-12-25')"));
        assertEquals(1, dao.countUsers());
    }

    @Test
    void accountsFromBeforeTheRuleAreKeptButNoMoreCanBeAdded() throws Exception {
        dao.insertFirstUser(user("admin"));
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "clerk", "password2");
        assertEquals(2, dao.countUsers(), "upgrading does not delete accounts");
        assertTrue(triggerExists());
        assertTrue(dao.findByUsername("admin").isPresent());
        assertTrue(dao.findByUsername("clerk").isPresent());

        assertThrows(UserDao.RegistrationClosedException.class, () -> dao.insertFirstUser(user("third")));
        assertThrows(SQLException.class, () -> executeDirectly("INSERT INTO users " + COLUMNS
                + " VALUES ('third', 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', '2026-12-25')"));
        assertEquals(2, dao.countUsers());
    }

    @Test
    void registrationsFromManyConnectionsAtOnceCreateExactlyOneAccount() throws Exception {
        // Each thread is like another copy of the app: its own DAO and its own connections to the same file.
        List<String> outcomes = atTheSameTime(() -> {
            UserDao own = new UserDao(new Database(database.file()));
            try {
                own.insertFirstUser(user("admin-" + Thread.currentThread().threadId()));
                return "created";
            } catch (UserDao.RegistrationClosedException e) {
                return "refused";
            }
        });
        assertEquals(1, outcomes.stream().filter("created"::equals).count(), outcomes.toString());
        assertEquals(THREADS - 1, outcomes.stream().filter("refused"::equals).count(), outcomes.toString());
        assertEquals(1, dao.countUsers());
    }

    @Test
    void plainInsertsFromManyConnectionsAtOnceCreateExactlyOneAccount() throws Exception {
        // No transaction or check in Java at all: only SQLite's write lock and the trigger.
        List<String> outcomes = atTheSameTime(() -> {
            try {
                executeDirectly("INSERT INTO users " + COLUMNS + " VALUES (?, 'aGFzaA==', 'c2FsdA==', 1000, 'a2V5', "
                        + "'2026-12-25')", "admin-" + Thread.currentThread().threadId());
                return "created";
            } catch (SQLException e) {
                return e.getMessage().contains(Messages.get(AuthService.REGISTRATION_CLOSED))
                        ? "refused" : "error: " + e.getMessage();
            }
        });
        assertEquals(1, outcomes.stream().filter("created"::equals).count(), outcomes.toString());
        assertEquals(THREADS - 1, outcomes.stream().filter("refused"::equals).count(), outcomes.toString());
        assertEquals(1, dao.countUsers());
    }
}
