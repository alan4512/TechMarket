package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.security.Session;

/**
 * The customer encryption as wired in the real app: AuthService derives the key at login, Session keeps it
 * in memory, and the customer service encrypts with it. Uses a temporary database only.
 */
class CustomerSecurityTest {

    private static final String PHONE = "+996 555 123 456";
    private static final String ADDRESS = "Бишкек, ул. Киевская 1";

    @TempDir Path tempDir;
    private Database database;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("secure.db"));
        AppContext.initialize(database);
        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
        AppContext.auth().login("admin", "password1".toCharArray());
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static Customer addAigul() throws ValidationException {
        return AppContext.customers().save(null, new CustomerInput("Aigul Bekova", PHONE, "aigul@example.com", ADDRESS));
    }

    private static boolean contains(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean contains(byte[] data, String text) {
        return contains(data, text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void neitherThePersonalDataNorTheKeyIsWrittenToTheDatabaseFile() throws Exception {
        addAigul();
        byte[] key = Session.encryptionKey().clone();
        byte[] file = Files.readAllBytes(database.file());

        assertTrue(contains(file, "Aigul Bekova"), "control: plain-text columns are found");
        assertFalse(contains(file, PHONE));
        assertFalse(contains(file, ADDRESS));
        assertFalse(contains(file, key), "the session key, raw");
        assertFalse(contains(file, Base64.getEncoder().encodeToString(key)), "the session key, Base64");
    }

    @Test
    void theSameAccountReadsItsDataAgainAfterLoggingInAgain() throws Exception {
        Customer saved = addAigul();
        AppContext.auth().logout();
        // Nothing about the key was stored: it is derived from the password again at login.
        AppContext.auth().login("admin", "password1".toCharArray());
        assertEquals(List.of(saved), AppContext.customers().search(""));
        assertEquals(PHONE, AppContext.customers().search("").get(0).phone());
    }

    @Test
    void afterLogoutCustomerDataCanNeitherBeReadNorWritten() throws Exception {
        addAigul();
        AppContext.auth().logout();
        assertThrows(DataAccessException.class, () -> AppContext.customers().search(""));
        assertThrows(DataAccessException.class, () -> AppContext.customers()
                .save(null, new CustomerInput("Bakyt", "+996 700 111 222", null, null)));
    }

    @Test
    void anOlderSecondAccountSeesNamesButNeitherPlainTextNorCiphertextOfPhoneAndAddress() throws Exception {
        addAigul();
        AppContext.auth().logout();
        // A second account can only exist in a database from before the one-account rule.
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "clerk", "password2");
        AppContext.auth().login("clerk", "password2".toCharArray());

        Customer seen = AppContext.customers().search("").get(0);
        assertEquals("Aigul Bekova", seen.name());
        assertTrue(seen.sensitiveDataUnavailable());
        assertNull(seen.phone());
        assertNull(seen.address());
    }
}
