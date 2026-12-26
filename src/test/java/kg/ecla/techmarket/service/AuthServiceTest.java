package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.security.LoginLockout;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.util.Messages;

class AuthServiceTest {

    @TempDir Path tempDir;
    private Database database;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        auth = new AuthService(new UserDao(database), new LoginLockout());
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static char[] pw(String s) {
        return s.toCharArray();
    }

    @Test
    void registerThenLoginOpensSessionWithKey() throws Exception {
        assertFalse(auth.hasUsers());
        auth.register("admin", pw("password1"), pw("password1"));
        assertTrue(auth.hasUsers());

        auth.login("admin", pw("password1"));
        assertTrue(Session.isActive());
        assertEquals(32, Session.encryptionKey().length);

        auth.logout();
        assertFalse(Session.isActive());
        assertThrows(IllegalStateException.class, Session::encryptionKey);
    }

    @Test
    void passwordIsNotStoredInPlainText() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        try (Connection c = database.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT password_hash, password_salt, key_salt, iterations FROM users")) {
            assertTrue(rs.next());
            assertFalse(rs.getString(1).contains("password1"));
            assertFalse(rs.getString(2).equals(rs.getString(3)), "key salt must differ from password salt");
            assertEquals(600_000, rs.getInt(4));
        }
    }

    @Test
    void validationRules() {
        assertEquals("Password must be at least 8 characters", assertThrows(AuthException.class,
                () -> auth.register("admin", pw("short"), pw("short"))).getMessage());
        assertEquals("Passwords do not match", assertThrows(AuthException.class,
                () -> auth.register("admin", pw("password1"), pw("password2"))).getMessage());
        assertThrows(AuthException.class, () -> auth.register("a", pw("password1"), pw("password1")));
    }

    @Test
    void afterTheFirstAccountRegistrationIsClosedForAnyName() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        for (String name : List.of("clerk", "ADMIN", "admin")) {
            AuthException e = assertThrows(AuthException.class, () -> auth.register(name, pw("password2"), pw("password2")));
            assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), e.getMessage());
        }
        // Closed comes first: invalid input gets the same answer, not a validation message.
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), assertThrows(AuthException.class,
                () -> auth.register("x", pw("short"), pw("other"))).getMessage());
        assertEquals(1, auth.accountCount());

        auth.login("admin", pw("password1"));
        assertTrue(Session.isActive(), "the administrator still signs in as before");
    }

    @Test
    void passwordsAreWipedFromMemoryEvenWhenRegistrationIsRefused() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        char[] password = pw("password2");
        char[] confirm = pw("password2");
        assertThrows(AuthException.class, () -> auth.register("clerk", password, confirm));
        assertArrayEquals(new char[9], password);
        assertArrayEquals(new char[9], confirm);
    }

    @Test
    void registrationsAtTheSameMomentCreateExactlyOneAccount() throws Exception {
        int copies = 8;
        ExecutorService pool = Executors.newFixedThreadPool(copies);
        try {
            CyclicBarrier start = new CyclicBarrier(copies);
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < copies; i++) {
                String name = "admin" + i;
                // Each thread is like another window of the app: its own service, DAO and connections.
                AuthService copy = new AuthService(new UserDao(new Database(database.file())), new LoginLockout());
                futures.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        copy.register(name, pw("password1"), pw("password1"));
                        return "created";
                    } catch (AuthException e) {
                        return e.getMessage();
                    }
                }));
            }
            List<String> outcomes = new ArrayList<>();
            for (Future<String> future : futures) {
                outcomes.add(future.get(60, TimeUnit.SECONDS));
            }
            assertEquals(1, outcomes.stream().filter("created"::equals).count(), outcomes.toString());
            assertEquals(copies - 1, outcomes.stream().filter(Messages.get(AuthService.REGISTRATION_CLOSED)::equals).count(),
                    outcomes.toString());
            assertEquals(1, auth.accountCount());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void registrationStaysClosedAfterARestart() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        // A restart: a new Database object for the same file, and the schema step that runs at every start.
        Database reopened = new Database(database.file());
        reopened.initSchema();
        AuthService afterRestart = new AuthService(new UserDao(reopened), new LoginLockout());

        assertTrue(afterRestart.hasUsers());
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), assertThrows(AuthException.class,
                () -> afterRestart.register("clerk", pw("password2"), pw("password2"))).getMessage());
        afterRestart.login("admin", pw("password1"));
        assertTrue(Session.isActive());
    }

    @Test
    void loggingOutDoesNotOpenRegistration() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        auth.login("admin", pw("password1"));
        auth.logout();
        assertFalse(Session.isActive());
        assertTrue(auth.hasUsers());
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), assertThrows(AuthException.class,
                () -> auth.register("clerk", pw("password2"), pw("password2"))).getMessage());
        assertEquals(1, auth.accountCount());
    }

    @Test
    void accountsFromBeforeTheRuleAreKeptAndCanStillSignIn() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "clerk", "password2");

        assertEquals(2, auth.accountCount());
        auth.login("clerk", pw("password2"));
        assertEquals("clerk", Session.user().username());
        auth.logout();
        auth.login("admin", pw("password1"));
        assertEquals("admin", Session.user().username());
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), assertThrows(AuthException.class,
                () -> auth.register("third", pw("password3"), pw("password3"))).getMessage());
        assertEquals(2, auth.accountCount());
    }

    @Test
    void wrongPasswordAndUnknownUserGiveSameMessage() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        String wrongPassword = assertThrows(AuthException.class, () -> auth.login("admin", pw("nope12345")))
                .getMessage();
        String unknownUser = assertThrows(AuthException.class, () -> auth.login("ghost", pw("password1")))
                .getMessage();
        assertEquals(Messages.get(AuthService.INVALID_CREDENTIALS), wrongPassword);
        assertEquals(Messages.get(AuthService.INVALID_CREDENTIALS), unknownUser);
    }

    @Test
    void fifthFailureLocksEvenCorrectPassword() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        for (int i = 0; i < 4; i++) {
            assertEquals(0, assertThrows(AuthException.class,
                    () -> auth.login("admin", pw("wrongpass"))).lockedSeconds());
        }
        AuthException fifth = assertThrows(AuthException.class, () -> auth.login("admin", pw("wrongpass")));
        assertTrue(fifth.lockedSeconds() > 0);
        AuthException whileLocked = assertThrows(AuthException.class, () -> auth.login("admin", pw("password1")));
        assertTrue(whileLocked.lockedSeconds() > 0);
        assertNotNull(whileLocked.getMessage());
        assertFalse(Session.isActive());
    }
}
