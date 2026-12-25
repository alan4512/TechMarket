package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.security.Crypto;
import kg.ecla.techmarket.security.PasswordUtil;

class CustomerDaoTest {

    private static final String PHONE = "+996 555 123 456";
    private static final String ADDRESS = "Бишкек, ул. Киевская 1";

    @TempDir Path tempDir;
    private Database database;
    /** Stands in for the key that Session holds after a login. */
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private CustomerDao dao;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        dao = new CustomerDao(database, () -> key);
    }

    private long insert(String name, String phone, String email, String address) {
        return dao.insert(new Customer(0, name, phone, email, address, "2026-12-25", false));
    }

    private static List<String> names(List<Customer> customers) {
        return customers.stream().map(Customer::name).toList();
    }

    /** The phone_enc and address_enc columns exactly as stored, i.e. what anyone opening the .db file sees. */
    private String[] storedColumns(long id) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT phone_enc, address_enc FROM customers WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return new String[] {rs.getString(1), rs.getString(2)};
            }
        }
    }

    private void addOrder(long customerId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO orders (customer_id, order_date, total) VALUES (?, '2026-12-25', 100)")) {
            ps.setLong(1, customerId);
            ps.executeUpdate();
        }
    }

    static boolean contains(byte[] data, String text) {
        byte[] needle = text.getBytes(StandardCharsets.UTF_8);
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

    @Test
    void insertAndFindByIdGiveBackThePlainValues() {
        long id = insert("Айгуль Бекова", PHONE, "aigul@example.com", ADDRESS);
        Customer c = dao.findById(id).orElseThrow();
        assertEquals("Айгуль Бекова", c.name());
        assertEquals(PHONE, c.phone());
        assertEquals("aigul@example.com", c.email());
        assertEquals(ADDRESS, c.address());
        assertEquals("2026-12-25", c.createdAt());
        assertFalse(c.sensitiveDataUnavailable());
        assertTrue(dao.findById(999).isEmpty());
    }

    @Test
    void phoneAndAddressAreStoredOnlyAsAesGcmCiphertext() throws SQLException {
        long id = insert("Aigul", PHONE, null, ADDRESS);
        String[] stored = storedColumns(id);
        for (int i = 0; i < 2; i++) {
            String plain = i == 0 ? PHONE : ADDRESS;
            assertNotEquals(plain, stored[i]);
            assertFalse(stored[i].contains("555") || stored[i].contains("Бишкек"), "no part of the value is readable");
            byte[] raw = Base64.getDecoder().decode(stored[i]);
            assertEquals(12 + plain.getBytes(StandardCharsets.UTF_8).length + 16, raw.length, "IV + ciphertext + tag");
            assertEquals(plain, Crypto.decrypt(stored[i], key));
        }
    }

    @Test
    void databaseFileContainsNameAndEmailButNeverThePhoneOrAddress() throws Exception {
        insert("Aigul Bekova", PHONE, "aigul@example.com", ADDRESS);
        byte[] file = Files.readAllBytes(database.file());
        // Control: plain-text columns are found, so a "not found" below is meaningful.
        assertTrue(contains(file, "Aigul Bekova"));
        assertTrue(contains(file, "aigul@example.com"));
        assertFalse(contains(file, PHONE));
        assertFalse(contains(file, "555 123"));
        assertFalse(contains(file, ADDRESS));
        assertFalse(contains(file, "Киевская"));
    }

    @Test
    void equalValuesGiveDifferentCiphertextEveryTime() throws SQLException {
        long first = insert("Aigul", PHONE, null, ADDRESS);
        long second = insert("Bakyt", PHONE, null, ADDRESS);
        String[] a = storedColumns(first);
        String[] b = storedColumns(second);
        assertNotEquals(a[0], b[0], "a random IV per value, so equal phones cannot be spotted");
        assertNotEquals(a[1], b[1]);

        assertTrue(dao.update(new Customer(first, "Aigul", PHONE, null, ADDRESS, "2026-12-25", false)));
        assertNotEquals(a[0], storedColumns(first)[0], "saving the same phone again encrypts it again");
    }

    @Test
    void missingOptionalValuesAreStoredAsNull() throws SQLException {
        long id = insert("Aigul", PHONE, null, null);
        assertNull(storedColumns(id)[1]);
        Customer c = dao.findById(id).orElseThrow();
        assertNull(c.email());
        assertNull(c.address());
        assertFalse(c.sensitiveDataUnavailable());
    }

    @Test
    void searchMatchesNameOrEmailInAnyCaseButNotTheEncryptedFields() {
        insert("Айгуль Бекова", PHONE, "aigul@example.com", ADDRESS);
        insert("bakyt Osmonov", "+996 700 111 222", null, null);
        insert("Nurlan", "+996 777 333 444", "nurlan@MAIL.kg", null);
        insert("Sale 50%", "+996 777 000 000", null, null);
        assertEquals(List.of("bakyt Osmonov", "Nurlan", "Sale 50%", "Айгуль Бекова"), names(dao.search("")));
        assertEquals(names(dao.search("")), names(dao.search(null)));
        assertEquals(List.of("Айгуль Бекова"), names(dao.search("АЙГУЛЬ")));
        assertEquals(List.of("bakyt Osmonov"), names(dao.search("  BAKYT ")));
        assertEquals(List.of("Nurlan"), names(dao.search("mail.KG")));
        assertEquals(List.of("Sale 50%"), names(dao.search("%")));
        assertTrue(dao.search("555").isEmpty(), "the encrypted phone is not searchable");
        assertTrue(dao.search("Бишкек").isEmpty(), "the encrypted address is not searchable");
    }

    @Test
    void updateChangesEverythingButTheCreationDate() {
        long id = insert("Aigul", PHONE, "aigul@example.com", ADDRESS);
        assertTrue(dao.update(new Customer(id, "Aigul Bekova", "+996 700 000 001", null, "Osh", "1999-01-01", false)));
        assertEquals(new Customer(id, "Aigul Bekova", "+996 700 000 001", null, "Osh", "2026-12-25", false),
                dao.findById(id).orElseThrow());
        assertFalse(dao.update(new Customer(999, "Ghost", PHONE, null, null, "2026-12-25", false)));
    }

    @Test
    void deleteRemovesTheCustomerAndReportsAMissingOne() {
        long id = insert("Aigul", PHONE, null, null);
        assertTrue(dao.delete(id));
        assertTrue(dao.findById(id).isEmpty());
        assertFalse(dao.delete(id));
    }

    @Test
    void foreignKeyProtectsCustomersWithOrders() throws SQLException {
        long id = insert("Aigul", PHONE, null, null);
        assertEquals(0, dao.countOrders(id));
        addOrder(id);
        addOrder(id);
        assertEquals(2, dao.countOrders(id));
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class, () -> dao.delete(id));
        assertEquals(ConstraintViolationException.Type.FOREIGN_KEY, e.type());
        assertTrue(dao.findById(id).isPresent());
        // ... and an order cannot point to a customer that does not exist.
        assertThrows(SQLException.class, () -> addOrder(999));
    }

    @Test
    void valuesEncryptedWithAnotherKeyAreMarkedUnavailableNotShown() {
        long id = insert("Aigul", PHONE, "aigul@example.com", ADDRESS);
        byte[] otherKey = PasswordUtil.pbkdf2("password2".toCharArray(), PasswordUtil.newSalt(), 1000);
        CustomerDao otherAccount = new CustomerDao(database, () -> otherKey);

        Customer seen = otherAccount.findById(id).orElseThrow();
        assertTrue(seen.sensitiveDataUnavailable());
        assertNull(seen.phone(), "neither plain text nor ciphertext");
        assertNull(seen.address());
        assertEquals("Aigul", seen.name());
        assertEquals("aigul@example.com", seen.email());
        assertEquals(List.of(seen), otherAccount.search(""));
    }

    @Test
    void valueChangedOutsideTheAppIsDetectedAndOnlyThatCustomerIsAffected() throws SQLException {
        long tampered = insert("Aigul", PHONE, null, ADDRESS);
        long intact = insert("Bakyt", "+996 700 111 222", null, null);
        byte[] raw = Base64.getDecoder().decode(storedColumns(tampered)[0]);
        raw[raw.length - 1] ^= 1; // flip one bit of the authentication tag
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE customers SET phone_enc = ? WHERE id = ?")) {
            ps.setString(1, Base64.getEncoder().encodeToString(raw));
            ps.setLong(2, tampered);
            ps.executeUpdate();
        }
        Customer changed = dao.findById(tampered).orElseThrow();
        assertTrue(changed.sensitiveDataUnavailable());
        assertNull(changed.phone(), "the changed ciphertext is not passed on");
        assertNull(changed.address(), "nor the intact address of the same customer");
        Customer ok = dao.findById(intact).orElseThrow();
        assertFalse(ok.sensitiveDataUnavailable());
        assertEquals("+996 700 111 222", ok.phone());
    }

    @Test
    void withoutASignedInUserNothingIsWrittenOrRead() throws SQLException {
        long id = insert("Aigul", PHONE, null, null);
        // Session.encryptionKey() throws exactly this after logout.
        CustomerDao loggedOut = new CustomerDao(database, () -> {
            throw new IllegalStateException("No active session");
        });
        assertThrows(DataAccessException.class, () -> loggedOut.insert(
                new Customer(0, "Bakyt", "+996 700 111 222", null, null, "2026-12-25", false)));
        assertThrows(DataAccessException.class, () -> loggedOut.update(
                new Customer(id, "Aigul", "+996 700 111 222", null, null, "2026-12-25", false)));
        assertThrows(DataAccessException.class, () -> loggedOut.search(""));
        assertThrows(DataAccessException.class, () -> loggedOut.findById(id));
        assertEquals(List.of("Aigul"), names(dao.search("")), "no row was added in plain text");
        assertEquals(PHONE, dao.findById(id).orElseThrow().phone(), "and the existing row was not changed");
    }

    @Test
    void toStringLeavesOutPersonalData() {
        String text = new Customer(7, "Aigul", PHONE, "aigul@example.com", ADDRESS, "2026-12-25", false).toString();
        assertEquals("Customer[id=7]", text);
    }
}
