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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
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

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Orders page (FXML + controller + service + DAO + SQLite) on the JavaFX thread, with a key in
 * Session as after a login. Modal dialogs are replaced by {@link FakeDialogs}; the new-order form and the
 * details window have their own tests.
 */
class OrdersScreenTest {

    private static final String TODAY = LocalDate.now().toString();

    @TempDir Path tempDir;
    private Database database;
    private Parent page;
    private OrdersController controller;
    private OrderService orders;
    private ProductService products;
    private Product laptop;
    private Product mouse;
    private Customer aigul;
    private Customer bakyt;
    private Order first;
    private Order second;
    private Order third;
    private final FakeDialogs dialogs = new FakeDialogs();

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("orders.db"));
        AppContext.initialize(database);
        User user = new User(1, "admin", new byte[32], PasswordUtil.newSalt(), 1000, PasswordUtil.newSalt(), "2026-12-25");
        Session.start(user, PasswordUtil.pbkdf2("password1".toCharArray(), user.keySalt(), 1000));
        orders = AppContext.orders();
        products = AppContext.products();
        Category electronics = AppContext.categories().create("Electronics", null);
        laptop = products.save(null, new ProductInput("Laptop", electronics.id(), "1199.99", "5", "2"));
        mouse = products.save(null, new ProductInput("Mouse", electronics.id(), "25.50", "10", "2"));
        aigul = AppContext.customers().save(null, new CustomerInput("Айгуль Бекова", "+996 555 123 456", null, null));
        bakyt = AppContext.customers().save(null, new CustomerInput("Bakyt Asanov", "0700 111 222", null, null));
        first = orders.create(aigul.id(), List.of(line(laptop, 1)));
        second = orders.create(bakyt.id(), List.of(line(mouse, 2), line(laptop, 1)));
        third = orders.create(aigul.id(), List.of(line(mouse, 1)));
        first = orders.cancel(first.id());
        FXMLLoader loader = Navigator.loader("orders.fxml");
        page = onFx(() -> Navigator.load(loader));
        controller = loader.getController();
        controller.setDialogs(dialogs);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static OrderItem line(Product product, int quantity) {
        return new OrderItem(product.id(), product.name(), quantity, product.price());
    }

    @SuppressWarnings("unchecked")
    private TableView<Order> table() {
        return (TableView<Order>) page.lookup("#orderTable");
    }

    private List<Long> rowIds() throws Exception {
        return onFx(() -> table().getItems().stream().map(Order::id).toList());
    }

    private Order row(Order order) throws Exception {
        return onFx(() -> findRow(order.id()));
    }

    private Order findRow(long id) {
        return table().getItems().stream().filter(o -> o.id() == id).findFirst().orElseThrow();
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

    @SuppressWarnings("unchecked")
    private void filter(OrderStatus status) throws Exception {
        runFx(() -> {
            ComboBox<OrdersController.StatusChoice> box = (ComboBox<OrdersController.StatusChoice>) page.lookup("#statusFilter");
            box.setValue(box.getItems().stream().filter(c -> c.status() == status).findFirst().orElseThrow());
        });
    }

    private int stock(Product product) {
        return products.search("", null).stream().filter(p -> p.id() == product.id()).findFirst().orElseThrow()
                .quantity();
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

    /** The rendered cell of the column with this header in the row of this order. */
    private TableCell<?, ?> cell(String columnHeader, long orderId) {
        for (Node node : table().lookupAll(".table-cell")) {
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() != null
                    && columnHeader.equals(cell.getTableColumn().getText())
                    && cell.getTableRow() != null
                    && cell.getTableRow().getItem() instanceof Order o && o.id() == orderId) {
                return cell;
            }
        }
        throw new AssertionError("No " + columnHeader + " cell in the row of order " + orderId);
    }

    private String cellText(String columnHeader, Order order) throws Exception {
        return onFx(() -> cell(columnHeader, order.id()).getText());
    }

    private Label badge(Order order) throws Exception {
        return onFx(() -> (Label) cell("Status", order.id()).getGraphic());
    }

    private Button rowButton(String styleClass, Order order) {
        return FxTestSupport.rowButton(table(), styleClass, item -> item instanceof Order o && o.id() == order.id());
    }

    @Test
    void tableShowsOrdersNewestFirstWithNumberCustomerDateItemsTotalAndStatus() throws Exception {
        assertEquals(List.of(third.id(), second.id(), first.id()), rowIds());
        assertEquals("3 orders", text("#countLabel"));
        assertFalse(visible("#clearFiltersLink"));
        assertEquals("", text("#statusLabel"));

        layOut();
        assertEquals("#" + second.id(), cellText("Order", second));
        assertEquals("Bakyt Asanov", cellText("Customer", second));
        assertEquals(Format.date(TODAY), cellText("Date", second));
        assertEquals("3", cellText("Items", second), "2 mice and 1 laptop");
        assertEquals("$1,250.99", cellText("Total", second));
        assertEquals("Completed", badge(second).getText());
        assertTrue(badge(second).getStyleClass().contains("badge-success"));
        assertEquals("Cancelled", badge(first).getText());
        assertTrue(badge(first).getStyleClass().contains("badge-danger"));

        assertTrue(onFx(() -> rowButton("cancel-action", second).isVisible()));
        assertFalse(onFx(() -> rowButton("cancel-action", first).isVisible()), "a cancelled order cannot be cancelled");
        assertTrue(onFx(() -> rowButton("view-action", first).isVisible()), "but it can still be viewed");
    }

    @Test
    void searchByOrderNumberOrCustomerNameAndFilterByStatus() throws Exception {
        search("#" + second.id());
        assertEquals(List.of(second.id()), rowIds());
        assertEquals("1 order", text("#countLabel"));
        assertTrue(visible("#clearFiltersLink"));
        search(String.valueOf(third.id()));
        assertEquals(List.of(third.id()), rowIds());
        search("айгуль");
        assertEquals(List.of(third.id(), first.id()), rowIds());
        search("nobody");
        assertEquals(List.of(), rowIds());
        assertEquals("No orders match your search.", placeholder());
        assertEquals("0 orders", text("#countLabel"));

        search("");
        filter(OrderStatus.CANCELLED);
        assertEquals(List.of(first.id()), rowIds());
        assertTrue(visible("#clearFiltersLink"));
        filter(OrderStatus.COMPLETED);
        assertEquals(List.of(third.id(), second.id()), rowIds());
        search("bakyt");
        assertEquals(List.of(second.id()), rowIds(), "search and filter together");
        filter(OrderStatus.PENDING);
        assertEquals(List.of(), rowIds());

        runFx(() -> ((Hyperlink) page.lookup("#clearFiltersLink")).fire());
        assertEquals(List.of(third.id(), second.id(), first.id()), rowIds());
        assertEquals("", onFx(() -> ((TextField) page.lookup("#searchField")).getText()));
        assertEquals("All statuses", onFx(() -> ((ComboBox<?>) page.lookup("#statusFilter")).getValue() instanceof
                OrdersController.StatusChoice c ? c.label() : null));
        assertFalse(visible("#clearFiltersLink"));
    }

    @Test
    void aNewOrderAppearsSelectedWithAConfirmation() throws Exception {
        dialogs.nextOrder = () -> orders.create(bakyt.id(), List.of(line(laptop, 2)));
        runFx(() -> ((Button) page.lookup("#newOrderButton")).fire());

        assertEquals(1, dialogs.createCalls);
        List<Long> ids = rowIds();
        assertEquals(4, ids.size());
        long created = ids.get(0);
        assertEquals(List.of(created, third.id(), second.id(), first.id()), ids, "the table was read again");
        assertEquals(created, (long) onFx(() -> table().getSelectionModel().getSelectedItem().id()));
        assertEquals("Order #" + created + " created: $2,399.98", text("#statusLabel"));
        assertEquals("4 orders", text("#countLabel"));
        assertEquals(2, stock(laptop), "5 - 1 (second) - 2 (new); the cancelled first order returned its laptop");
    }

    @Test
    void aClosedNewOrderWindowChangesNothing() throws Exception {
        dialogs.nextOrder = () -> null;
        runFx(() -> ((Button) page.lookup("#newOrderButton")).fire());
        assertEquals(1, dialogs.createCalls);
        assertEquals(List.of(third.id(), second.id(), first.id()), rowIds());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void cancelAsksFirstThenReturnsTheStockAndUpdatesTheRow() throws Exception {
        assertEquals(4, stock(laptop));
        assertEquals(7, stock(mouse));
        Order secondRow = row(second);

        dialogs.confirm = false;
        runFx(() -> controller.cancel(secondRow));
        assertEquals(second.id(), dialogs.lastConfirmed.id());
        assertEquals(OrderStatus.COMPLETED, row(second).status(), "\"Keep order\" changes nothing");
        assertEquals(4, stock(laptop));

        dialogs.confirm = true;
        runFx(() -> controller.cancel(secondRow));
        assertEquals(OrderStatus.CANCELLED, row(second).status());
        assertEquals(5, stock(laptop));
        assertEquals(9, stock(mouse));
        assertEquals("Order #" + second.id() + " cancelled; its products are back in stock", text("#statusLabel"));
        assertEquals(second.id(), (long) onFx(() -> table().getSelectionModel().getSelectedItem().id()));
        assertEquals(List.of(), dialogs.errors);
        layOut();
        assertFalse(onFx(() -> rowButton("cancel-action", second).isVisible()));
    }

    @Test
    void theQuestionNamesTheOrderAndTheButtonsKeepTheOrderByDefault() throws Exception {
        assertEquals("Order #" + second.id() + " for \"Bakyt Asanov\" ($1,250.99) will be marked as cancelled, "
                + "and its 3 units will be returned to stock. This cannot be undone.",
                OrdersController.cancelQuestion(second));
        runFx(() -> {
            Alert alert = Alerts.actionConfirmation(null, "Cancel order #2?", "question", "Cancel order", "Keep order");
            List<ButtonType> buttons = alert.getDialogPane().getButtonTypes();
            assertEquals(List.of("Cancel order", "Keep order"), buttons.stream().map(ButtonType::getText).toList());
            Button cancelOrder = (Button) alert.getDialogPane().lookupButton(buttons.get(0));
            Button keepOrder = (Button) alert.getDialogPane().lookupButton(buttons.get(1));
            assertFalse(cancelOrder.isDefaultButton(), "Enter must not cancel an order by accident");
            assertTrue(cancelOrder.getStyleClass().contains("danger-button"));
            assertTrue(keepOrder.isDefaultButton());
        });
    }

    @Test
    void anOrderCancelledInAnotherWindowIsReportedAndItsStockIsNotReturnedTwice() throws Exception {
        Order stale = row(second);
        orders.cancel(second.id()); // for example in another window of the app
        assertEquals(5, stock(laptop));
        assertEquals(9, stock(mouse));

        dialogs.confirm = true;
        runFx(() -> controller.cancel(stale));
        assertEquals(List.of("Order #" + second.id() + " is already cancelled. "
                + "Its products were returned to stock when it was cancelled."), dialogs.errors);
        assertEquals(5, stock(laptop), "not 6");
        assertEquals(9, stock(mouse), "not 11");
        assertEquals(OrderStatus.CANCELLED, row(second).status(), "the table was read again");
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void viewShowsTheOrderWithItsLinesAndTheCustomer() throws Exception {
        layOut();
        runFx(() -> rowButton("view-action", second).fire());
        OrderDetails details = dialogs.lastDetails;
        assertEquals(second, details.order());
        assertEquals(List.of(line(mouse, 2), line(laptop, 1)), details.items());
        assertEquals("0700 111 222", details.customer().phone(), "decrypted for the details window");

        runFx(() -> {
            table().getSelectionModel().select(findRow(third.id()));
            FxTestSupport.pressKey(table(), KeyCode.ENTER);
        });
        assertEquals(third.id(), dialogs.lastDetails.order().id());

        runFx(() -> {
            table().getSelectionModel().select(findRow(third.id()));
            FxTestSupport.pressKey(table(), KeyCode.DELETE);
        });
        assertNull(dialogs.lastConfirmed, "the Delete key does not cancel an order");
        assertEquals(List.of(), dialogs.errors);
    }

    @Test
    void anOrderThatNoLongerExistsIsReportedAndDisappears() throws Exception {
        Order stale = row(third);
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM orders WHERE id = ?")) {
            ps.setLong(1, third.id()); // only possible outside the app; its lines go with it (ON DELETE CASCADE)
            ps.executeUpdate();
        }
        runFx(() -> controller.view(stale));
        assertEquals(List.of("This order no longer exists. It may have been deleted."), dialogs.errors);
        assertNull(dialogs.lastDetails);
        assertEquals(List.of(second.id(), first.id()), rowIds());
    }

    @Test
    void anEmptyDatabaseShowsAHelpfulPlaceholder() throws Exception {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM orders")) {
            ps.executeUpdate();
        }
        refresh();
        assertEquals(List.of(), rowIds());
        assertEquals("No orders yet. Click \"New order\" to create the first one.", placeholder());
        assertEquals("0 orders", text("#countLabel"));
    }

    @Test
    void databaseErrorsAreShownWithoutCrashingThePage() throws Exception {
        Order stale = row(second);
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DROP TABLE order_items")) {
            ps.execute();
        }
        refresh();
        assertEquals(List.of(), rowIds());
        assertEquals("Could not load orders: Cannot search orders", placeholder());
        assertEquals("0 orders", text("#countLabel"));

        runFx(() -> controller.view(stale));
        dialogs.confirm = true;
        runFx(() -> controller.cancel(stale));
        assertEquals(List.of("Could not load the order: Cannot load order",
                "Could not cancel the order: Cannot cancel order"), dialogs.errors);
    }

    /** Records what the page asked for and answers with prepared results. */
    private static final class FakeDialogs implements OrdersController.Dialogs {
        Callable<Order> nextOrder;
        int createCalls;
        OrderDetails lastDetails;
        Order lastConfirmed;
        boolean confirm;
        final List<String> errors = new ArrayList<>();

        @Override
        public Optional<Order> createOrder() {
            createCalls++;
            try {
                return Optional.ofNullable(nextOrder == null ? null : nextOrder.call());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public void showDetails(OrderDetails details) {
            lastDetails = details;
        }

        @Override
        public boolean confirmCancel(Order order) {
            lastConfirmed = order;
            return confirm;
        }

        @Override
        public void showError(String message) {
            errors.add(message);
        }
    }
}
