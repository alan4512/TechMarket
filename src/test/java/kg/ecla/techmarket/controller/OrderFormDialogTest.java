package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;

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

/** The "New order" dialog on a temporary database: lines, prices, subtotals, total, messages and saving. */
class OrderFormDialogTest {

    @TempDir Path tempDir;
    private Database database;
    /** Stands in for the key that Session holds after a login. */
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private OrderService orders;
    private ProductService products;
    private CustomerService customers;
    private Category electronics;
    private Product laptop;
    private Product mouse;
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
        customers = new CustomerService(customerDao);
        products = new ProductService(new ProductDao(database));
        orders = new OrderService(new OrderDao(database), customerDao);
        electronics = new CategoryService(new CategoryDao(database)).create("Electronics", null);
        laptop = products.save(null, new ProductInput("Laptop", electronics.id(), "1199.99", "5", "2"));
        mouse = products.save(null, new ProductInput("Mouse", electronics.id(), "25.50", "10", "2"));
        products.save(null, new ProductInput("Cable", electronics.id(), "9.99", "0", "2"));
        customers.save(null, new CustomerInput("Айгуль Бекова", "+996 555 123 456", "aigul@example.com", null));
        bakyt = customers.save(null, new CustomerInput("Bakyt Asanov", "0700 111 222", null, null));
    }

    private OrderFormDialog open() throws Exception {
        return onFx(() -> new OrderFormDialog(null, orders, customers, products));
    }

    private static Node node(OrderFormDialog d, String id) {
        return d.dialog().getDialogPane().getContent().lookup(id);
    }

    private static String text(OrderFormDialog d, String id) throws Exception {
        return onFx(() -> switch (node(d, id)) {
            case Label label -> label.getText();
            case TextInputControl field -> field.getText();
            default -> throw new AssertionError(id + " has no text");
        });
    }

    private static boolean visible(OrderFormDialog d, String id) throws Exception {
        return onFx(() -> node(d, id).isVisible());
    }

    @SuppressWarnings("unchecked")
    private static void chooseCustomer(OrderFormDialog d, String name) throws Exception {
        runFx(() -> {
            ComboBox<Customer> box = (ComboBox<Customer>) node(d, "#customerBox");
            box.setValue(box.getItems().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow());
        });
    }

    @SuppressWarnings("unchecked")
    private static void chooseProduct(OrderFormDialog d, String name) throws Exception {
        runFx(() -> {
            ComboBox<Product> box = (ComboBox<Product>) node(d, "#productBox");
            box.setValue(name == null ? null
                    : box.getItems().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow());
        });
    }

    private static void typeQuantity(OrderFormDialog d, String quantity) throws Exception {
        runFx(() -> ((TextInputControl) node(d, "#quantityField")).setText(quantity));
    }

    /** Chooses the product, types the quantity and clicks "+ Add". */
    private static void addLine(OrderFormDialog d, String product, String quantity) throws Exception {
        chooseProduct(d, product);
        typeQuantity(d, quantity);
        runFx(() -> ((Button) node(d, "#addItemButton")).fire());
    }

    private static void clickCreate(OrderFormDialog d) throws Exception {
        runFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(OrderFormDialog.CREATE)).fire());
    }

    private static Order result(OrderFormDialog d) throws Exception {
        return onFx(() -> d.dialog().getResult());
    }

    @SuppressWarnings("unchecked")
    private static TableView<OrderItem> linesTable(OrderFormDialog d) {
        return (TableView<OrderItem>) node(d, "#itemsTable");
    }

    private static List<OrderItem> lines(OrderFormDialog d) throws Exception {
        return onFx(() -> List.copyOf(linesTable(d).getItems()));
    }

    @SuppressWarnings("unchecked")
    private static List<String> productChoices(OrderFormDialog d) throws Exception {
        return onFx(() -> ((ComboBox<Product>) node(d, "#productBox")).getItems().stream()
                .map(OrderFormController::productText).toList());
    }

    /** Table cells only exist after CSS and layout. The dialog is never shown; its own scene is laid out instead. */
    private static void layOut(OrderFormDialog d) throws Exception {
        runFx(() -> {
            DialogPane pane = d.dialog().getDialogPane();
            if (pane.getScene() == null) {
                new Scene(pane);
            }
            Parent root = pane.getScene().getRoot();
            root.applyCss();
            root.layout();
        });
    }

    /** The text of the rendered cell of this column in the line of this product. */
    private static String cellText(OrderFormDialog d, String columnHeader, String productName) throws Exception {
        layOut(d);
        return onFx(() -> {
            for (Node n : linesTable(d).lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> cell && cell.getTableColumn() != null
                        && columnHeader.equals(cell.getTableColumn().getText()) && cell.getTableRow() != null
                        && cell.getTableRow().getItem() instanceof OrderItem item
                        && item.productName().equals(productName)) {
                    return cell.getText();
                }
            }
            throw new AssertionError("No " + columnHeader + " cell in the line of " + productName);
        });
    }

    private static void clickRemove(OrderFormDialog d, String productName) throws Exception {
        layOut(d);
        runFx(() -> FxTestSupport.rowButton(linesTable(d), "remove-action",
                item -> item instanceof OrderItem i && i.productName().equals(productName)).fire());
    }

    private int stock(Product product) {
        return products.search("", null).stream().filter(p -> p.id() == product.id()).findFirst().orElseThrow()
                .quantity();
    }

    private int orderCount() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM orders");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    @Test
    void buildsTheOrderWithPricesSubtotalsAndTotalThenCreatesIt() throws Exception {
        OrderFormDialog d = open();
        assertEquals("New order", onFx(() -> d.dialog().getTitle()));
        assertEquals("Create order",
                onFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(OrderFormDialog.CREATE)).getText()));
        assertEquals("No customer chosen yet", text(d, "#summaryCustomer"));
        assertEquals("No products yet", text(d, "#summaryItems"));
        assertEquals("$0.00", text(d, "#totalLabel"));
        assertEquals("1", text(d, "#quantityField"));
        assertEquals(List.of("Cable — $9.99 — out of stock", "Laptop — $1,199.99 — 5 in stock",
                "Mouse — $25.50 — 10 in stock"), productChoices(d), "the current prices and stock");

        chooseCustomer(d, "Айгуль Бекова");
        assertEquals("Customer: Айгуль Бекова", text(d, "#summaryCustomer"));
        addLine(d, "Laptop", "2");
        assertEquals(List.of(new OrderItem(laptop.id(), "Laptop", 2, new BigDecimal("1199.99"))), lines(d));
        assertNull(onFx(() -> ((ComboBox<?>) node(d, "#productBox")).getValue()), "ready for the next product");
        assertEquals("1", text(d, "#quantityField"));
        addLine(d, "Mouse", " 3 ");

        assertEquals("$1,199.99", cellText(d, "Unit price", "Laptop"));
        assertEquals("2", cellText(d, "Quantity", "Laptop"));
        assertEquals("$2,399.98", cellText(d, "Subtotal", "Laptop"));
        assertEquals("$25.50", cellText(d, "Unit price", "Mouse"));
        assertEquals("$76.50", cellText(d, "Subtotal", "Mouse"));
        assertEquals("2 products, 5 units", text(d, "#summaryItems"));
        assertEquals("$2,476.48", text(d, "#totalLabel"));

        clickRemove(d, "Mouse");
        assertEquals("1 product, 2 units", text(d, "#summaryItems"));
        assertEquals("$2,399.98", text(d, "#totalLabel"));
        addLine(d, "Mouse", "3");
        assertEquals("$2,476.48", text(d, "#totalLabel"));

        clickCreate(d);
        Order created = result(d);
        assertEquals(new BigDecimal("2476.48"), created.total());
        assertEquals("Айгуль Бекова", created.customerName());
        assertEquals(5, created.itemCount());
        assertEquals(3, stock(laptop));
        assertEquals(7, stock(mouse));
    }

    @Test
    void everyRuleIsExplainedNextToItsFieldAndNothingIsSaved() throws Exception {
        OrderFormDialog d = open();
        clickCreate(d);
        assertEquals("Choose a customer", text(d, "#customerError"));
        assertEquals("Add at least one product to the order", text(d, "#itemsError"));
        assertNull(result(d));

        addLine(d, null, "1");
        assertEquals("Choose a product", text(d, "#productError"));
        addLine(d, "Laptop", "0");
        assertEquals("Quantity must be at least 1", text(d, "#quantityError"));
        assertFalse(visible(d, "#productError"));
        addLine(d, "Laptop", "abc");
        assertEquals("Quantity must be a whole number", text(d, "#quantityError"));
        addLine(d, "Laptop", "-3");
        assertEquals("Quantity cannot be negative", text(d, "#quantityError"));
        addLine(d, "Laptop", "6");
        assertEquals("Only 5 in stock", text(d, "#quantityError"));
        typeQuantity(d, "5");
        assertFalse(visible(d, "#quantityError"), "a message disappears when its field is changed");
        addLine(d, "Cable", "1");
        assertEquals("This product is out of stock", text(d, "#productError"));
        assertEquals(List.of(), lines(d), "no invalid line was added");

        addLine(d, "Laptop", "1");
        assertEquals(1, lines(d).size());
        addLine(d, "Laptop", "2");
        assertEquals("This product is already in the order. Remove its line to change the quantity.",
                text(d, "#productError"));
        assertEquals(1, lines(d).size(), "no second line for the same product");

        clickCreate(d);
        assertEquals("Choose a customer", text(d, "#customerError"));
        assertFalse(visible(d, "#itemsError"), "the order has a line now");
        assertNull(result(d));
        assertEquals(0, orderCount());
        assertEquals(5, stock(laptop));
    }

    @Test
    void enterInTheQuantityFieldAddsTheLineAndDoesNotCreateTheOrder() throws Exception {
        OrderFormDialog d = open();
        chooseCustomer(d, "Bakyt Asanov");
        chooseProduct(d, "Mouse");
        typeQuantity(d, "4");
        ActionEvent enter = new ActionEvent();
        runFx(() -> node(d, "#quantityField").fireEvent(enter));
        assertEquals(List.of(new OrderItem(mouse.id(), "Mouse", 4, new BigDecimal("25.50"))), lines(d));
        assertNull(result(d));
        assertEquals(0, orderCount());
    }

    @Test
    void stockAndPriceChangesFromAnotherWindowAreShownAndTheOrderUsesTheCurrentValues() throws Exception {
        OrderFormDialog d = open();
        chooseCustomer(d, "Айгуль Бекова");
        addLine(d, "Laptop", "5");
        addLine(d, "Mouse", "1");
        orders.create(bakyt.id(), List.of(new OrderItem(laptop.id(), "Laptop", 2, laptop.price()))); // another window

        clickCreate(d);
        assertEquals("Not enough stock for \"Laptop\": 3 available, 5 in the order.", text(d, "#itemsError"));
        assertNull(result(d));
        assertTrue(productChoices(d).contains("Laptop — $1,199.99 — 3 in stock"), "the list shows the stock now");
        assertEquals(1, orderCount(), "only the other window's order");

        clickRemove(d, "Laptop");
        products.save(products.find(mouse.id()),
                new ProductInput("Mouse", electronics.id(), "27", "10", "2")); // another window
        clickCreate(d);
        assertEquals("The price of \"Mouse\" has changed from $25.50 to $27.00. Check the order and save it again.",
                text(d, "#itemsError"));
        assertEquals(List.of(new OrderItem(mouse.id(), "Mouse", 1, new BigDecimal("27.00"))), lines(d),
                "the line has the current price now");
        assertEquals("$27.00", text(d, "#totalLabel"));
        assertNull(result(d));

        clickCreate(d);
        assertEquals(new BigDecimal("27.00"), result(d).total(), "saved with the price the window shows");
        assertEquals(9, stock(mouse));
    }

    @Test
    void aDatabaseErrorKeepsTheDialogOpenWithEverythingEntered() throws Exception {
        OrderFormDialog d = open();
        chooseCustomer(d, "Bakyt Asanov");
        addLine(d, "Laptop", "1");
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DROP TABLE order_items")) {
            ps.execute();
        }
        clickCreate(d);
        assertEquals("Could not save: Cannot create order", text(d, "#formError"));
        assertNull(result(d));
        assertEquals(1, lines(d).size(), "the lines are kept");
        assertEquals(0, orderCount(), "the order row was rolled back");
        assertEquals(5, stock(laptop));
    }

    @Test
    void withoutCustomersOrProductsTheListsSayWhereToAddThem() throws Exception {
        Database empty = new Database(tempDir.resolve("empty.db"));
        empty.initSchema();
        CustomerDao customerDao = new CustomerDao(empty, () -> key);
        OrderFormDialog d = onFx(() -> new OrderFormDialog(null, new OrderService(new OrderDao(empty), customerDao),
                new CustomerService(customerDao), new ProductService(new ProductDao(empty))));
        assertEquals("No customers yet: add one on the Customers page first",
                onFx(() -> ((ComboBox<?>) node(d, "#customerBox")).getPromptText()));
        assertEquals("No products yet: add them on the Products page first",
                onFx(() -> ((ComboBox<?>) node(d, "#productBox")).getPromptText()));
        assertFalse(visible(d, "#formError"), "an empty database is not an error");
    }
}
