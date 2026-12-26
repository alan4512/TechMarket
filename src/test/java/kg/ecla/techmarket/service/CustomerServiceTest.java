package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.util.Messages;

class CustomerServiceTest {

    private static final String PHONE = "+996 555 123 456";

    @TempDir Path tempDir;
    private Database database;
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private CustomerService service;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        service = new CustomerService(new CustomerDao(database, () -> key));
    }

    private Customer add(String name, String phone, String email, String address) throws ValidationException {
        return service.save(null, new CustomerInput(name, phone, email, address));
    }

    private Map<String, String> errorsFor(String name, String phone, String email, String address) {
        return assertThrows(ValidationException.class,
                () -> add(name, phone, email, address)).fieldErrors();
    }

    private String phoneError(String phone) {
        return errorsFor("Aigul", phone, null, null).get(CustomerService.PHONE);
    }

    private String emailError(String email) {
        return errorsFor("Aigul", PHONE, email, null).get(CustomerService.EMAIL);
    }

    /** The general (not field-specific) message of the expected ValidationException. */
    private static String generalError(Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertTrue(e.fieldErrors().isEmpty());
        return e.getMessage();
    }

    private void addOrder(long customerId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO orders (customer_id, order_date, total) VALUES (?, '2026-12-25', 100)")) {
            ps.setLong(1, customerId);
            ps.executeUpdate();
        }
    }

    @Test
    void addTrimsEverythingAndStoresEmptyOptionalFieldsAsNull() throws ValidationException {
        Customer c = add("  Aigul Bekova ", "  " + PHONE + " ", "   ", "  ");
        assertTrue(c.id() > 0);
        assertEquals("Aigul Bekova", c.name());
        assertEquals(PHONE, c.phone());
        assertNull(c.email());
        assertNull(c.address());
        assertEquals(LocalDate.now().toString(), c.createdAt());
        assertEquals(List.of(c), service.search(""));
    }

    @Test
    void nameRules() throws ValidationException {
        assertEquals("Customer name is required", errorsFor("  ", PHONE, null, null).get(CustomerService.NAME));
        assertEquals("Name must be at least 2 characters", errorsFor("A", PHONE, null, null).get(CustomerService.NAME));
        assertEquals("Name must be at most 100 characters",
                errorsFor("x".repeat(101), PHONE, null, null).get(CustomerService.NAME));
        assertEquals("Ай", add("Ай", PHONE, null, null).name());
        assertEquals(100, add("y".repeat(100), PHONE, null, null).name().length());
    }

    @Test
    void phoneRules() throws ValidationException {
        assertEquals("Phone is required", phoneError("   "));
        assertEquals("Use only digits, spaces, brackets, hyphens and a + at the start", phoneError("555-CALL-NOW"));
        assertEquals("Use only digits, spaces, brackets, hyphens and a + at the start", phoneError("996+555123456"));
        assertEquals("Phone must have 7 to 15 digits", phoneError("+996 555"));      // 6 digits
        assertEquals("Phone must have 7 to 15 digits", phoneError("1234567890123456")); // 16 digits
        assertEquals("1234567", add("Seven", "1234567", null, null).phone());
        assertEquals("+123 456 789 012 345", add("Fifteen", "+123 456 789 012 345", null, null).phone());
        assertEquals("+996 (555) 12-34-56", add("Formatted", "+996 (555) 12-34-56", null, null).phone());
    }

    @Test
    void emailRules() throws ValidationException {
        assertEquals("Enter a valid email, for example name@example.com", emailError("aigul"));
        assertEquals("Enter a valid email, for example name@example.com", emailError("aigul@"));
        assertEquals("Enter a valid email, for example name@example.com", emailError("aigul@example"));
        assertEquals("Enter a valid email, for example name@example.com", emailError("ai gul@example.com"));
        assertEquals("Email must be at most 100 characters", emailError("a".repeat(89) + "@example.com"));
        assertEquals("aigul@example.com", add("Aigul", PHONE, " aigul@example.com ", null).email());
        assertEquals("айгуль@почта.кг", add("Aigul 2", PHONE, "айгуль@почта.кг", null).email());
    }

    @Test
    void addressLength() throws ValidationException {
        assertEquals("Address must be at most 200 characters",
                errorsFor("Aigul", PHONE, null, "x".repeat(201)).get(CustomerService.ADDRESS));
        assertEquals(200, add("Aigul", PHONE, null, "x".repeat(200)).address().length());
    }

    @Test
    void everyInvalidFieldIsReportedAtOnceAndNothingIsSaved() {
        Map<String, String> errors = errorsFor("", "phone?", "not-an-email", "x".repeat(201));
        assertEquals(Set.of(CustomerService.NAME, CustomerService.PHONE, CustomerService.EMAIL, CustomerService.ADDRESS),
                errors.keySet());
        assertTrue(service.search("").isEmpty());
    }

    @Test
    void messagesAndToStringNeverContainTheEnteredPersonalData() {
        String secretPhone = "+996 555 98x7";
        String secretEmail = "secret.person@example";
        ValidationException e = assertThrows(ValidationException.class,
                () -> add("Aigul", secretPhone, secretEmail, "x".repeat(201)));
        for (String message : e.fieldErrors().values()) {
            assertFalse(message.contains("555") || message.contains("secret") || message.contains("xxx"), message);
        }
        String input = new CustomerInput("Aigul", secretPhone, secretEmail, "Osh").toString();
        assertFalse(input.contains("Aigul") || input.contains("555") || input.contains("secret") || input.contains("Osh"));
    }

    @Test
    void updateKeepsIdAndCreationDateAndStoresTheNewValues() throws ValidationException {
        Customer original = add("Aigul", PHONE, "aigul@example.com", "Bishkek");
        Customer updated = service.save(original.id(), new CustomerInput("Aigul Bekova", "+996 700 000 001", "", "Osh"));
        assertEquals(new Customer(original.id(), "Aigul Bekova", "+996 700 000 001", null, "Osh",
                original.createdAt(), false), updated);
        assertEquals(List.of(updated), service.search(""));
    }

    @Test
    void updateValidatesLikeAdd() throws ValidationException {
        Customer c = add("Aigul", PHONE, null, null);
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.save(c.id(), new CustomerInput("A", "", null, null)));
        assertEquals("Name must be at least 2 characters", e.fieldErrors().get(CustomerService.NAME));
        assertEquals("Phone is required", e.fieldErrors().get(CustomerService.PHONE));
        assertEquals(PHONE, service.search("").get(0).phone());
    }

    @Test
    void updatingACustomerThatWasDeletedIsReported() throws ValidationException {
        Customer c = add("Aigul", PHONE, null, null);
        service.delete(c.id());
        assertEquals(Messages.get(CustomerService.NO_LONGER_EXISTS),
                generalError(() -> service.save(c.id(), new CustomerInput("Aigul", PHONE, null, null))));
        assertTrue(service.search("").isEmpty(), "the update did not create a new row");
    }

    @Test
    void searchUsesNameAndEmail() throws ValidationException {
        Customer aigul = add("Айгуль", PHONE, "aigul@example.com", null);
        add("Bakyt", "+996 700 111 222", null, null);
        assertEquals(List.of(aigul), service.search("айгуль"));
        assertEquals(List.of(aigul), service.search("EXAMPLE.COM"));
    }

    @Test
    void customerWithoutOrdersCanBeDeleted() throws ValidationException {
        Customer c = add("Aigul", PHONE, null, null);
        assertDoesNotThrow(() -> service.checkCanDelete(c.id()));
        service.delete(c.id());
        assertTrue(service.search("").isEmpty());
    }

    @Test
    void customerWithOrdersCannotBeDeletedAndTheMessageSaysWhy() throws Exception {
        Customer c = add("Aigul Bekova", PHONE, null, null);
        addOrder(c.id());
        assertEquals("\"Aigul Bekova\" cannot be deleted because this customer has 1 order. "
                + "Customers with orders are kept for the sales history.",
                generalError(() -> service.checkCanDelete(c.id())));
        addOrder(c.id());
        assertEquals("\"Aigul Bekova\" cannot be deleted because this customer has 2 orders. "
                + "Customers with orders are kept for the sales history.", generalError(() -> service.delete(c.id())));
        assertEquals(List.of(c), service.search(""));
    }

    @Test
    void deletingACustomerThatNoLongerExistsIsReported() {
        assertEquals(Messages.get(CustomerService.NO_LONGER_EXISTS), generalError(() -> service.checkCanDelete(999)));
        assertEquals(Messages.get(CustomerService.NO_LONGER_EXISTS), generalError(() -> service.delete(999)));
    }

    @Test
    void foreignKeyStopsTheDeleteIfAnOrderAppearsAfterTheCheck() throws Exception {
        // The service's own count misses the order, as if it was placed a moment later;
        // the database's ON DELETE RESTRICT must still refuse, and the message uses the real count.
        CustomerDao racyDao = new CustomerDao(database, () -> key) {
            private boolean firstCount = true;

            @Override
            public int countOrders(long customerId) {
                if (firstCount) {
                    firstCount = false;
                    return 0;
                }
                return super.countOrders(customerId);
            }
        };
        CustomerService racyService = new CustomerService(racyDao);
        Customer c = racyService.save(null, new CustomerInput("Aigul", PHONE, null, null));
        addOrder(c.id());
        assertEquals(CustomerService.inUseMessage("Aigul", 1), generalError(() -> racyService.delete(c.id())));
        assertEquals(List.of(c), service.search(""));
    }
}
