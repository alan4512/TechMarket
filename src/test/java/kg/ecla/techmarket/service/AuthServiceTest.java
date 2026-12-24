package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.LoginLockout;
import kg.ecla.techmarket.security.Session;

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
    void usernameMustBeUniqueIgnoringCase() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        AuthException e = assertThrows(AuthException.class,
                () -> auth.register("ADMIN", pw("password1"), pw("password1")));
        assertEquals("This username is already taken", e.getMessage());
    }

    @Test
    void wrongPasswordAndUnknownUserGiveSameMessage() throws Exception {
        auth.register("admin", pw("password1"), pw("password1"));
        String wrongPassword = assertThrows(AuthException.class, () -> auth.login("admin", pw("nope12345")))
                .getMessage();
        String unknownUser = assertThrows(AuthException.class, () -> auth.login("ghost", pw("password1")))
                .getMessage();
        assertEquals(AuthService.INVALID_CREDENTIALS, wrongPassword);
        assertEquals(AuthService.INVALID_CREDENTIALS, unknownUser);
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
