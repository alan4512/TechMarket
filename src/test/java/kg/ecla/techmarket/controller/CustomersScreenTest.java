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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Customers page (FXML + controller + service + DAO + SQLite) on the JavaFX thread.
 * A key is put into Session the way a login does (the login itself is tested in CustomerSecurityTest and
 * ScreensSmokeTest). Modal dialogs are replaced by {@link FakeDialogs}; the form is tested in CustomerFormDialogTest.
 */
class CustomersScreenTest {

    private static final String MUTED = "cell-muted";
    private static final String AIGUL_PHONE = "+996 555 123 456";
    private static final String AIGUL_ADDRESS = "Бишкек, ул. Киевская 1";

    @TempDir Path tempDir;
    private Database database;
    private Parent page;
    private CustomersController controller;
    private CustomerService customers;
    private Customer aigul;
    private Customer bakyt;
    private Customer chris;
    private final FakeDialogs dialogs = new FakeDialogs();

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("customers.db"));
        AppContext.initialize(database);
        User user = new User(1, "admin", new byte[32], PasswordUtil.newSalt(), 1000, PasswordUtil.newSalt(), "2026-12-25");
        Session.start(user, PasswordUtil.pbkdf2("password1".toCharArray(), user.keySalt(), 1000));
        customers = AppContext.customers();
        aigul = customers.save(null, new CustomerInput("Айгуль Бекова", AIGUL_PHONE, "aigul@example.com", AIGUL_ADDRESS));
        bakyt = customers.save(null, new CustomerInput("Bakyt Asanov", "0700 111 222", null, "Ош,\nул. Ленина 5"));
        chris = customers.save(null, new CustomerInput("Chris Lee", "+1 (415) 555-0100", "CHRIS@Mail.com", null));
        FXMLLoader loader = Navigator.loader("customers.fxml");
        page = onFx(() -> Navigator.load(loader));
        controller = loader.getController();
        controller.setDialogs(dialogs);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @SuppressWarnings("unchecked")
    private TableView<Customer> table() {
        return (TableView<Customer>) page.lookup("#customerTable");
    }

    private List<String> rowNames() throws Exception {
        return onFx(() -> table().getItems().stream().map(Customer::name).toList());
    }

    private Customer row(String name) throws Exception {
        return onFx(() -> findRow(name));
    }

    private Customer findRow(String name) {
        return table().getItems().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    private String selectedName() throws Exception {
        return onFx(() -> table().getSelectionModel().getSelectedItem().name());
    }

    private String text(String id) throws Exception {
        return onFx(() -> ((Label) page.lookup(id)).getText());
    }

    private boolean visible(String id) throws Exception {
        return onFx(() -> page.lookup(id).isVisible());
    }

    private String placeholder() throws Exception {
        return onFx(() -> ((Label) table().getPlaceholder()).getText());
    }

    private void search(String text) throws Exception {
        runFx(() -> ((TextField) page.lookup("#searchField")).setText(text));
    }

    /** Makes the page read the database again, the way typing in the search field does. */
    private void refresh() throws Exception {
        search("x");
        search("");
    }

    /** Table cells only exist after CSS and layout, so attach the page to a (never shown) scene. */
    private void layOut() throws Exception {
        runFx(() -> {
            if (page.getScene() == null) {
                new Scene(page, 1240, 780);
            }
            page.applyCss();
            page.layout();
        });
    }

    private String cellText(String columnHeader, String customerName) throws Exception {
        return onFx(() -> cell(columnHeader, customerName).getText());
    }

    private boolean muted(String columnHeader, String customerName) throws Exception {
        return onFx(() -> cell(columnHeader, customerName).getStyleClass().contains(MUTED));
    }

    /** Every text the table shows: cell texts and their tooltips. */
    private List<String> shownTexts() throws Exception {
        return onFx(() -> table().lookupAll(".table-cell").stream()
                .filter(node -> node instanceof TableCell<?, ?>)
                .map(node -> (TableCell<?, ?>) node)
                .flatMap(cell -> Stream.of(cell.getText(), cell.getTooltip() == null ? null : cell.getTooltip().getText()))
                .filter(Objects::nonNull)
                .toList());
    }

    /** The phone_enc and address_enc values exactly as stored in the database file. */
    private List<String> storedCiphertexts() throws SQLException {
        List<String> values = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT phone_enc, address_enc FROM customers");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                for (int column = 1; column <= 2; column++) {
                    if (rs.getString(column) != null) {
                        values.add(rs.getString(column));
                    }
                }
            }
        }
        return values;
    }

    private void assertNoCiphertextIsShown() throws Exception {
        List<String> stored = storedCiphertexts();
        assertFalse(stored.isEmpty());
        List<String> shown = shownTexts();
        assertTrue(shown.contains("Айгуль Бекова"), "control: the texts of the cells were collected");
        for (String ciphertext : stored) {
            String start = ciphertext.substring(0, 16);
            assertTrue(shown.stream().noneMatch(text -> text.contains(start)), "ciphertext shown in the table");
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

    @Test
    void tableShowsDecryptedPhoneAndAddressNeverCiphertext() throws Exception {
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals("3 customers", text("#countLabel"));
        assertFalse(visible("#clearSearchLink"));
        assertFalse(visible("#unavailableNotice"));
        assertEquals("", text("#statusLabel"));

        layOut();
        assertEquals(AIGUL_PHONE, cellText("Phone", "Айгуль Бекова"));
        assertEquals(AIGUL_ADDRESS, cellText("Address", "Айгуль Бекова"));
        assertEquals("aigul@example.com", cellText("Email", "Айгуль Бекова"));
        assertEquals("+1 (415) 555-0100", cellText("Phone", "Chris Lee"));
        assertEquals("Ош, ул. Ленина 5", cellText("Address", "Bakyt Asanov"), "a multi-line address on one line");
        assertEquals("Ош,\nул. Ленина 5", onFx(() -> cell("Address", "Bakyt Asanov").getTooltip().getText()));
        assertEquals("—", cellText("Email", "Bakyt Asanov"));
        assertTrue(muted("Email", "Bakyt Asanov"));
        assertEquals("—", cellText("Address", "Chris Lee"));
        assertTrue(muted("Address", "Chris Lee"));
        assertFalse(muted("Phone", "Chris Lee"));

        assertFalse(storedCiphertexts().contains(AIGUL_PHONE), "control: the database holds ciphertext");
        assertNoCiphertextIsShown();
    }

    @Test
    void searchFindsNameOrEmailInAnyCaseButNotTheEncryptedPhoneOrAddress() throws Exception {
        search("айгуль");
        assertEquals(List.of("Айгуль Бекова"), rowNames());
        assertEquals("1 customer", text("#countLabel"));
        assertTrue(visible("#clearSearchLink"));

        search("AIGUL@EXAMPLE");
        assertEquals(List.of("Айгуль Бекова"), rowNames(), "found by email");
        search("mail.com");
        assertEquals(List.of("Chris Lee"), rowNames(), "the email is matched in any case");

        search("555");
        assertEquals(List.of(), rowNames(), "phones are encrypted, so they cannot be searched");
        assertEquals("No customers match your search.", placeholder());
        assertEquals("0 customers", text("#countLabel"));
        search("Бишкек");
        assertEquals(List.of(), rowNames(), "addresses are encrypted, so they cannot be searched");
        search("%");
        assertEquals(List.of(), rowNames(), "% is searched as a character, not as a LIKE wildcard");

        runFx(() -> ((Hyperlink) page.lookup("#clearSearchLink")).fire());
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals("", onFx(() -> ((TextField) page.lookup("#searchField")).getText()));
        assertFalse(visible("#clearSearchLink"));
    }

    @Test
    void addRefreshesTableSelectsTheNewCustomerAndConfirms() throws Exception {
        dialogs.nextResult = () -> customers.save(null, new CustomerInput("Daniyar", "+996 777 000 111", null, null));
        runFx(() -> ((Button) page.lookup("#addButton")).fire());

        assertEquals(1, dialogs.editCalls);
        assertNull(dialogs.lastEdited, "Add opens an empty form");
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Daniyar", "Айгуль Бекова"), rowNames());
        assertEquals("Daniyar", selectedName());
        assertEquals("Customer \"Daniyar\" added", text("#statusLabel"));
        assertEquals("4 customers", text("#countLabel"));
        layOut();
        assertEquals("+996 777 000 111", cellText("Phone", "Daniyar"));
    }

    @Test
    void cancelledFormChangesNothing() throws Exception {
        dialogs.nextResult = () -> null;
        runFx(() -> ((Button) page.lookup("#addButton")).fire());
        Customer chrisRow = row("Chris Lee");
        runFx(() -> controller.edit(chrisRow));
        assertEquals(2, dialogs.editCalls);
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void editOpensTheDecryptedCustomerAndShowsTheNewValues() throws Exception {
        dialogs.nextResult = () -> customers.save(chris.id(),
                new CustomerInput("Chris Lee", "+1 415 555 0199", "chris@example.org", "San Francisco"));
        Customer chrisRow = row("Chris Lee");
        runFx(() -> controller.edit(chrisRow));

        assertEquals(chris, dialogs.lastEdited, "the form gets the row's customer with the plain phone");
        assertEquals("+1 (415) 555-0100", dialogs.lastEdited.phone());
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals("Chris Lee", selectedName());
        assertEquals("Customer \"Chris Lee\" updated", text("#statusLabel"));
        layOut();
        assertEquals("+1 415 555 0199", cellText("Phone", "Chris Lee"));
        assertEquals("chris@example.org", cellText("Email", "Chris Lee"));
        assertEquals("San Francisco", cellText("Address", "Chris Lee"));
        assertFalse(muted("Address", "Chris Lee"));
        assertNoCiphertextIsShown();
    }

    @Test
    void customerWithoutOrdersIsDeletedOnlyAfterConfirmation() throws Exception {
        Customer bakytRow = row("Bakyt Asanov");
        dialogs.confirm = false;
        runFx(() -> controller.delete(bakytRow));
        assertEquals(bakyt, dialogs.lastConfirmed);
        assertEquals(3, rowNames().size());
        assertEquals(3, customers.search("").size());

        dialogs.confirm = true;
        runFx(() -> controller.delete(bakytRow));
        assertEquals(List.of("Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals(2, customers.search("").size());
        assertEquals("Customer \"Bakyt Asanov\" deleted", text("#statusLabel"));
        assertEquals("2 customers", text("#countLabel"));
        assertEquals(List.of(), dialogs.errors);
    }

    @Test
    void customerWithOrdersExplainsWhyInsteadOfAskingToConfirm() throws Exception {
        addOrder(aigul.id());
        Customer aigulRow = row("Айгуль Бекова");
        dialogs.confirm = true;
        runFx(() -> controller.delete(aigulRow));

        assertEquals(List.of("\"Айгуль Бекова\" cannot be deleted because this customer has 1 order. "
                + "Customers with orders are kept for the sales history."), dialogs.errors);
        assertNull(dialogs.lastConfirmed, "no \"Are you sure?\" for a delete that cannot happen");
        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Айгуль Бекова"), rowNames());
        assertEquals("Айгуль Бекова", selectedName(), "the row stays selected");
        assertEquals(3, customers.search("").size());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void customerDeletedElsewhereIsReportedAndDisappears() throws Exception {
        Customer stale = row("Bakyt Asanov");
        customers.delete(bakyt.id()); // for example removed in another window of the app
        dialogs.confirm = true;
        runFx(() -> controller.delete(stale));
        assertEquals(List.of("This customer no longer exists. It may have been deleted."), dialogs.errors);
        assertNull(dialogs.lastConfirmed);
        assertEquals(List.of("Chris Lee", "Айгуль Бекова"), rowNames());
    }

    @Test
    void rowButtonsAndKeysAreWiredToThisTable() throws Exception {
        layOut();
        runFx(() -> rowButton("edit-action", "Chris Lee").fire());
        assertEquals(chris, dialogs.lastEdited);

        runFx(() -> {
            table().getSelectionModel().select(findRow("Айгуль Бекова"));
            FxTestSupport.pressKey(table(), KeyCode.ENTER);
        });
        assertEquals(aigul, dialogs.lastEdited);

        addOrder(aigul.id());
        dialogs.confirm = true;
        runFx(() -> rowButton("delete-action", "Айгуль Бекова").fire());
        assertEquals(1, dialogs.errors.size(), "Aigul has an order, so her Delete button explains why");

        runFx(() -> {
            table().getSelectionModel().select(findRow("Bakyt Asanov"));
            FxTestSupport.pressKey(table(), KeyCode.DELETE);
        });
        assertEquals(bakyt, dialogs.lastConfirmed);
        assertEquals(List.of("Chris Lee", "Айгуль Бекова"), rowNames());
    }

    @Test
    void emptyDatabaseShowsAHelpfulPlaceholder() throws Exception {
        for (Customer c : customers.search("")) {
            customers.delete(c.id());
        }
        refresh();
        assertEquals(List.of(), rowNames());
        assertEquals("No customers yet. Click \"Add customer\" to create the first one.", placeholder());
        assertEquals("0 customers", text("#countLabel"));
    }

    @Test
    void valuesThatCannotBeDecryptedShowUnavailableAndANoticeNeverTheCiphertext() throws Exception {
        // Saved by another account, whose key is different (see the multi-account note in AI_LOG.md).
        byte[] otherKey = PasswordUtil.pbkdf2("password2".toCharArray(), PasswordUtil.newSalt(), 1000);
        long elenaId = new CustomerDao(database, () -> otherKey).insert(new Customer(0, "Elena Petrova",
                "+7 912 345 67 89", "elena@example.com", "Москва", "2026-12-25", false));
        refresh();

        assertEquals(List.of("Bakyt Asanov", "Chris Lee", "Elena Petrova", "Айгуль Бекова"), rowNames());
        assertTrue(visible("#unavailableNotice"));
        assertEquals(Messages.get(CustomersController.UNAVAILABLE_NOTICE), text("#unavailableNotice"));
        layOut();
        assertEquals("Unavailable", cellText("Phone", "Elena Petrova"));
        assertEquals("Unavailable", cellText("Address", "Elena Petrova"));
        assertTrue(muted("Phone", "Elena Petrova"));
        assertNull(onFx(() -> cell("Phone", "Elena Petrova").getTooltip()));
        assertEquals("elena@example.com", cellText("Email", "Elena Petrova"), "the email is not encrypted");
        assertEquals("—", cellText("Address", "Chris Lee"), "an address that was never entered is still a dash");
        assertEquals(AIGUL_PHONE, cellText("Phone", "Айгуль Бекова"), "the other customers are not affected");
        assertNoCiphertextIsShown();

        dialogs.confirm = true;
        runFx(() -> controller.delete(findRow("Elena Petrova")));
        assertEquals(List.of(), dialogs.errors, "such a customer can still be deleted");
        assertFalse(customers.search("").stream().anyMatch(c -> c.id() == elenaId));
        assertFalse(visible("#unavailableNotice"), "the notice goes away with the last such customer");
    }

    @Test
    void databaseErrorsAreShownWithoutCrashingThePage() throws Exception {
        Customer stale = row("Bakyt Asanov");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DROP TABLE customers")) {
            ps.execute();
        }
        refresh();
        assertEquals(List.of(), rowNames());
        assertEquals("Could not load customers: Cannot search customers", placeholder());
        assertEquals("0 customers", text("#countLabel"));

        dialogs.confirm = true;
        runFx(() -> controller.delete(stale));
        assertEquals(List.of("Could not delete the customer: Cannot load customer"), dialogs.errors);
        assertNull(dialogs.lastConfirmed);
    }

    @Test
    void withoutASignedInUserNoCustomerDataIsLeftOnScreen() throws Exception {
        Session.clear(); // what logout does
        refresh();
        assertEquals(List.of(), rowNames(), "the rows loaded before are removed, not kept on screen");
        assertEquals("Could not load customers: Customer data is encrypted and nobody is signed in", placeholder());
    }

    private Button rowButton(String styleClass, String customerName) {
        return FxTestSupport.rowButton(table(), styleClass,
                item -> item instanceof Customer c && c.name().equals(customerName));
    }

    /** The rendered cell of the column with this header in the row of this customer. */
    private TableCell<?, ?> cell(String columnHeader, String customerName) {
        for (Node node : table().lookupAll(".table-cell")) {
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() != null
                    && columnHeader.equals(cell.getTableColumn().getText())
                    && cell.getTableRow() != null
                    && cell.getTableRow().getItem() instanceof Customer c
                    && c.name().equals(customerName)) {
                return cell;
            }
        }
        throw new AssertionError("No " + columnHeader + " cell in the row of " + customerName);
    }

    /** Records what the page asked for and answers with prepared results. */
    private static final class FakeDialogs implements CustomersController.Dialogs {
        Callable<Customer> nextResult;
        int editCalls;
        Customer lastEdited;
        Customer lastConfirmed;
        boolean confirm;
        final List<String> errors = new ArrayList<>();

        @Override
        public Optional<Customer> editCustomer(Customer customer) {
            editCalls++;
            lastEdited = customer;
            try {
                return Optional.ofNullable(nextResult == null ? null : nextResult.call());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean confirmDelete(Customer customer) {
            lastConfirmed = customer;
            return confirm;
        }

        @Override
        public void showError(String message) {
            errors.add(message);
        }
    }
}
