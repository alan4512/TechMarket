package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;

/** The order details window: what it shows, with the prices stored in the order and the decrypted contact. */
class OrderDetailsDialogTest {

    private static final String PHONE = "+996 555 123 456";
    private static final String ADDRESS = "Бишкек, ул. Киевская 1";

    @TempDir Path tempDir;
    private Database database;
    /** Stands in for the key that Session holds after a login. */
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private OrderService orders;
    private ProductService products;
    private Category electronics;
    private Product laptop;
    private Product mouse;
    private Customer aigul;
    private Customer bakyt;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("orders.db"));
        database.initSchema();
        CustomerDao customerDao = new CustomerDao(database, () -> key);
        CustomerService customers = new CustomerService(customerDao);
        products = new ProductService(new ProductDao(database));
        orders = new OrderService(new OrderDao(database), customerDao);
        electronics = new CategoryService(new CategoryDao(database)).create("Electronics", null);
        laptop = products.save(null, new ProductInput("Laptop", electronics.id(), "1199.99", "5", "2"));
        mouse = products.save(null, new ProductInput("Mouse", electronics.id(), "25.50", "10", "2"));
        aigul = customers.save(null, new CustomerInput("Айгуль Бекова", PHONE, "aigul@example.com", ADDRESS));
        bakyt = customers.save(null, new CustomerInput("Bakyt Asanov", "0700 111 222", null, null));
    }

    private static OrderItem line(Product product, int quantity) {
        return new OrderItem(product.id(), product.name(), quantity, product.price());
    }

    private OrderDetailsDialog open(long orderId) throws Exception {
        var details = orders.details(orderId);
        OrderDetailsDialog d = onFx(() -> new OrderDetailsDialog(null, details));
        runFx(() -> {
            DialogPane pane = d.dialog().getDialogPane();
            if (pane.getScene() == null) {
                new Scene(pane);
            }
            Parent root = pane.getScene().getRoot();
            root.applyCss();
            root.layout();
        });
        return d;
    }

    private static Label label(OrderDetailsDialog d, String id) {
        return (Label) d.dialog().getDialogPane().getContent().lookup(id);
    }

    private static String text(OrderDetailsDialog d, String id) throws Exception {
        return onFx(() -> label(d, id).getText());
    }

    private static boolean visible(OrderDetailsDialog d, String id) throws Exception {
        return onFx(() -> label(d, id).isVisible());
    }

    private static boolean muted(OrderDetailsDialog d, String id) throws Exception {
        return onFx(() -> label(d, id).getStyleClass().contains("muted"));
    }

    /** The texts of the rendered cells of the lines table, row by row: product, quantity, unit price, subtotal. */
    private static List<List<String>> rows(OrderDetailsDialog d) throws Exception {
        return onFx(() -> {
            TableView<?> table = (TableView<?>) d.dialog().getDialogPane().getContent().lookup("#itemsTable");
            List<List<String>> rows = new ArrayList<>();
            for (int row = 0; row < table.getItems().size(); row++) {
                List<String> cells = new ArrayList<>();
                for (var column : table.getColumns()) {
                    cells.add(cellText(table, row, column.getText()));
                }
                rows.add(cells);
            }
            return rows;
        });
    }

    private static String cellText(TableView<?> table, int row, String columnHeader) {
        for (Node node : table.lookupAll(".table-cell")) {
            if (node instanceof TableCell<?, ?> cell && cell.getIndex() == row && cell.getTableColumn() != null
                    && columnHeader.equals(cell.getTableColumn().getText()) && cell.getTableRow() != null
                    && cell.getTableRow().getItem() != null) {
                return cell.getText();
            }
        }
        throw new AssertionError("No " + columnHeader + " cell in row " + row);
    }

    /** Every text of the window, to check that no ciphertext is ever shown. */
    private static List<String> allTexts(OrderDetailsDialog d) throws Exception {
        return onFx(() -> {
            List<String> texts = new ArrayList<>();
            for (Node node : d.dialog().getDialogPane().lookupAll("*")) {
                if (node instanceof Label label) {
                    texts.add(label.getText());
                } else if (node instanceof TableCell<?, ?> cell) {
                    texts.add(cell.getText());
                }
            }
            return texts;
        });
    }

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

    @Test
    void showsNumberDateStatusCustomerContactLinesAndTotal() throws Exception {
        Order order = orders.create(aigul.id(), List.of(line(laptop, 2), line(mouse, 3)));
        OrderDetailsDialog d = open(order.id());

        assertEquals("Order #" + order.id(), onFx(() -> d.dialog().getTitle()));
        assertEquals("Order #" + order.id(), text(d, "#titleLabel"));
        assertEquals("Completed", text(d, "#statusBadge"));
        assertTrue(onFx(() -> label(d, "#statusBadge").getStyleClass().contains("badge-success")));
        assertEquals("Created on " + Format.date(LocalDate.now()), text(d, "#dateLabel"));
        assertFalse(visible(d, "#cancelledNotice"));

        assertEquals("Айгуль Бекова", text(d, "#customerNameLabel"));
        assertEquals(PHONE, text(d, "#phoneLabel"), "decrypted with the session key");
        assertEquals("aigul@example.com", text(d, "#emailLabel"));
        assertEquals(ADDRESS, text(d, "#addressLabel"));
        assertFalse(muted(d, "#phoneLabel"));
        assertFalse(visible(d, "#unavailableNotice"));

        assertEquals(List.of(List.of("Laptop", "2", "$1,199.99", "$2,399.98"),
                List.of("Mouse", "3", "$25.50", "$76.50")), rows(d));
        assertEquals("2 products, 5 units", text(d, "#itemsSummary"));
        assertEquals("$2,476.48", text(d, "#totalLabel"));
        assertEquals("Close", onFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(OrderDetailsDialog.CLOSE))
                .getText()));
        assertEquals(1, onFx(() -> d.dialog().getDialogPane().getButtonTypes().size()), "nothing can be edited here");
    }

    @Test
    void showsThePricesOfTheOrderNotTheCurrentOnes() throws Exception {
        Order order = orders.create(bakyt.id(), List.of(line(laptop, 2)));
        products.save(products.find(laptop.id()), new ProductInput("Laptop", electronics.id(), "899", "3", "2"));
        OrderDetailsDialog d = open(order.id());
        assertEquals(List.of(List.of("Laptop", "2", "$1,199.99", "$2,399.98")), rows(d));
        assertEquals("$2,399.98", text(d, "#totalLabel"));
        assertEquals("1 product, 2 units", text(d, "#itemsSummary"));
    }

    @Test
    void aCancelledOrderSaysSo() throws Exception {
        Order order = orders.create(bakyt.id(), List.of(line(mouse, 1)));
        orders.cancel(order.id());
        OrderDetailsDialog d = open(order.id());
        assertEquals("Cancelled", text(d, "#statusBadge"));
        assertTrue(onFx(() -> label(d, "#statusBadge").getStyleClass().contains("badge-danger")));
        assertTrue(visible(d, "#cancelledNotice"));
        assertEquals("This order was cancelled. Its products were returned to stock.", text(d, "#cancelledNotice"));
        assertEquals("$25.50", text(d, "#totalLabel"), "the total is kept");
    }

    @Test
    void missingContactDetailsAreShownAsMutedDashes() throws Exception {
        Order order = orders.create(bakyt.id(), List.of(line(mouse, 1)));
        OrderDetailsDialog d = open(order.id());
        assertEquals("0700 111 222", text(d, "#phoneLabel"));
        assertEquals("—", text(d, "#emailLabel"));
        assertEquals("—", text(d, "#addressLabel"));
        assertTrue(muted(d, "#emailLabel"));
        assertTrue(muted(d, "#addressLabel"));
        assertFalse(visible(d, "#unavailableNotice"));
    }

    @Test
    void contactThatCannotBeDecryptedIsUnavailableAndNoCiphertextIsShown() throws Exception {
        // Saved by another account, whose key is different.
        byte[] otherKey = PasswordUtil.pbkdf2("password2".toCharArray(), PasswordUtil.newSalt(), 1000);
        long elenaId = new CustomerDao(database, () -> otherKey).insert(new Customer(0, "Elena Petrova",
                "+7 912 345 67 89", "elena@example.com", "Москва", "2026-12-25", false));
        Order order = orders.create(elenaId, List.of(line(mouse, 1)));
        OrderDetailsDialog d = open(order.id());

        assertEquals("Elena Petrova", text(d, "#customerNameLabel"));
        assertEquals("Unavailable", text(d, "#phoneLabel"));
        assertEquals("Unavailable", text(d, "#addressLabel"));
        assertTrue(muted(d, "#phoneLabel"));
        assertEquals("elena@example.com", text(d, "#emailLabel"), "the email is not encrypted");
        assertTrue(visible(d, "#unavailableNotice"));
        assertEquals(Messages.get(OrderDetailsController.UNAVAILABLE_NOTICE), text(d, "#unavailableNotice"));

        List<String> shown = allTexts(d);
        assertTrue(shown.contains("Elena Petrova"), "control: the texts of the window were collected");
        for (String ciphertext : storedCiphertexts()) {
            String start = ciphertext.substring(0, 16);
            assertTrue(shown.stream().noneMatch(text -> text != null && text.contains(start)),
                    "ciphertext shown in the window");
        }
    }
}
