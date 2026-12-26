package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;

/** The "Add customer" and "Edit customer" dialog, on a temporary database. */
class CustomerFormDialogTest {

    private static final String PHONE = "+996 555 123 456";
    private static final String ADDRESS = "Бишкек, ул. Киевская 1";

    @TempDir Path tempDir;
    private Database database;
    /** Stands in for the key that Session holds after a login. */
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private CustomerService customers;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("customers.db"));
        database.initSchema();
        customers = new CustomerService(new CustomerDao(database, () -> key));
    }

    private static Node node(CustomerFormDialog d, String id) {
        return d.dialog().getDialogPane().getContent().lookup(id);
    }

    private static String text(CustomerFormDialog d, String id) throws Exception {
        return onFx(() -> switch (node(d, id)) {
            case Label label -> label.getText();
            case TextInputControl field -> field.getText();
            default -> throw new AssertionError(id + " has no text");
        });
    }

    private static boolean visible(CustomerFormDialog d, String id) throws Exception {
        return onFx(() -> node(d, id).isVisible());
    }

    private static void type(CustomerFormDialog d, String id, String text) throws Exception {
        runFx(() -> ((TextInputControl) node(d, id)).setText(text));
    }

    private static void clickSave(CustomerFormDialog d) throws Exception {
        runFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(FormDialog.SAVE)).fire());
    }

    private static Customer result(CustomerFormDialog d) throws Exception {
        return onFx(() -> d.dialog().getResult());
    }

    @Test
    void validatesEveryFieldThenAddsTheCustomer() throws Exception {
        CustomerFormDialog d = onFx(() -> new CustomerFormDialog(null, customers, null));
        assertEquals("Add customer", onFx(() -> d.dialog().getTitle()));
        assertEquals("Add customer", text(d, "#titleLabel"));
        assertFalse(visible(d, "#unavailableNotice"));
        assertEquals("The phone and address are stored encrypted.", text(d, "#encryptionHint"));

        clickSave(d);
        assertEquals("Customer name is required", text(d, "#nameError"));
        assertEquals("Phone is required", text(d, "#phoneError"));
        assertFalse(visible(d, "#emailError"), "email and address are optional");
        assertFalse(visible(d, "#addressError"));
        assertNull(result(d));

        type(d, "#nameField", "Aigul Bekova");
        type(d, "#phoneField", "555-12");
        type(d, "#emailField", "aigul@");
        type(d, "#addressField", "x".repeat(201));
        clickSave(d);
        assertEquals("", text(d, "#nameError"));
        assertEquals("Phone must have 7 to 15 digits", text(d, "#phoneError"));
        assertEquals("Enter a valid email, for example name@example.com", text(d, "#emailError"));
        assertEquals("Address must be at most 200 characters", text(d, "#addressError"));
        assertNull(result(d));
        assertEquals(List.of(), customers.search(""), "nothing is saved while a field is invalid");

        type(d, "#phoneField", " " + PHONE + " ");
        type(d, "#emailField", "aigul@example.com");
        type(d, "#addressField", ADDRESS);
        assertFalse(visible(d, "#phoneError"), "a message disappears when its field is changed");
        clickSave(d);
        Customer created = result(d);
        assertTrue(created.id() > 0);
        assertEquals("Aigul Bekova", created.name());
        assertEquals(PHONE, created.phone(), "the result is the decrypted, trimmed value");
        assertEquals("aigul@example.com", created.email());
        assertEquals(ADDRESS, created.address());
        assertEquals(List.of(created), customers.search(""));
    }

    @Test
    void editShowsThePlainValuesAndUpdatesTheSameCustomer() throws Exception {
        Customer aigul = customers.save(null, new CustomerInput("Aigul Bekova", PHONE, "aigul@example.com", ADDRESS));
        CustomerFormDialog d = onFx(() -> new CustomerFormDialog(null, customers, aigul));
        assertEquals("Edit customer", onFx(() -> d.dialog().getTitle()));
        assertEquals("Edit customer", text(d, "#titleLabel"));
        assertEquals("Aigul Bekova", text(d, "#nameField"));
        assertEquals(PHONE, text(d, "#phoneField"), "decrypted, not the stored ciphertext");
        assertEquals("aigul@example.com", text(d, "#emailField"));
        assertEquals(ADDRESS, text(d, "#addressField"));
        assertFalse(visible(d, "#unavailableNotice"));
        assertFalse(visible(d, "#phoneError"), "no errors before the first save");

        type(d, "#phoneField", "+996 (700) 98-76-54");
        type(d, "#emailField", "");
        type(d, "#addressField", "   ");
        clickSave(d);
        Customer updated = result(d);
        assertEquals(new Customer(aigul.id(), "Aigul Bekova", "+996 (700) 98-76-54", null, null, aigul.createdAt(), false),
                updated);
        assertEquals(List.of(updated), customers.search(""));
    }

    @Test
    void customerWhosePhoneAndAddressCannotBeDecryptedMustGetThemAgain() throws Exception {
        // Saved by another account: its key is different, so this key cannot decrypt the phone and address.
        byte[] otherKey = PasswordUtil.pbkdf2("password2".toCharArray(), PasswordUtil.newSalt(), 1000);
        long id = new CustomerDao(database, () -> otherKey)
                .insert(new Customer(0, "Bakyt Asanov", "+996 700 111 222", "bakyt@example.com", "Ош", "2026-12-20", false));
        Customer unreadable = customers.search("").get(0);
        assertTrue(unreadable.sensitiveDataUnavailable());

        CustomerFormDialog d = onFx(() -> new CustomerFormDialog(null, customers, unreadable));
        assertTrue(visible(d, "#unavailableNotice"));
        assertEquals(Messages.get(CustomerFormController.UNAVAILABLE_NOTICE), text(d, "#unavailableNotice"));
        assertEquals("Bakyt Asanov", text(d, "#nameField"));
        assertEquals("bakyt@example.com", text(d, "#emailField"), "the email is not encrypted, so it is still known");
        assertEquals("", text(d, "#phoneField"), "neither the old value nor its ciphertext is shown");
        assertEquals("", text(d, "#addressField"));

        clickSave(d);
        assertEquals("Phone is required", text(d, "#phoneError"));
        assertNull(result(d));

        type(d, "#phoneField", "+996 700 111 333");
        clickSave(d);
        assertEquals(new Customer(id, "Bakyt Asanov", "+996 700 111 333", "bakyt@example.com", null, "2026-12-20", false),
                result(d), "saved again with this account's key, so it can be read from now on");
        assertFalse(customers.search("").get(0).sensitiveDataUnavailable());
    }

    @Test
    void databaseErrorKeepsTheDialogOpenWithAMessage() throws Exception {
        CustomerFormDialog d = onFx(() -> new CustomerFormDialog(null, customers, null));
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DROP TABLE customers")) {
            ps.execute();
        }
        type(d, "#nameField", "Aigul Bekova");
        type(d, "#phoneField", PHONE);
        clickSave(d);
        assertEquals("Could not save: Cannot create customer", text(d, "#formError"));
        assertNull(result(d));
        assertEquals("Aigul Bekova", text(d, "#nameField"), "what the user typed is kept");
    }
}
