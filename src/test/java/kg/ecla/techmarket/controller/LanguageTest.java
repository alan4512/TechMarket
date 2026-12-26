package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.InvalidDatabaseException;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.PseudoLanguage;
import kg.ecla.techmarket.util.RowActions;

/**
 * Texts that many screens share (statuses, buttons of dialogs and rows, messages of the services) follow a
 * change of the language. The test language puts every text of the text files in «».
 */
class LanguageTest {

    @TempDir Path tempDir;
    private Database database;
    private CategoryService categories;
    private ProductService products;
    private CustomerService customers;
    private OrderService orders;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("language.db"));
        database.initSchema();
        categories = new CategoryService(new CategoryDao(database));
        products = new ProductService(new ProductDao(database));
        customers = new CustomerService(customerDao(database));
        orders = new OrderService(new OrderDao(database), customerDao(database));
        PseudoLanguage.use();
    }

    private static CustomerDao customerDao(Database database) {
        byte[] testKey = new byte[32];
        return new CustomerDao(database, () -> testKey);
    }

    @AfterEach
    void english() {
        PseudoLanguage.backToEnglish();
    }

    private static void assertTranslated(Collection<String> texts) {
        List<String> english = texts.stream().filter(t -> !t.startsWith("«") || !t.endsWith("»")).toList();
        assertEquals(List.of(), english, "not from the text files");
        assertTrue(!texts.isEmpty());
    }

    private static List<String> buttons(DialogPane pane) {
        return pane.getButtonTypes().stream().map(type -> ((Button) pane.lookupButton(type)).getText()).toList();
    }

    private static ValidationException refused(org.junit.jupiter.api.function.Executable action) {
        return assertThrows(ValidationException.class, action);
    }

    @Test
    void namesOfStatusesPeriodsAndReasons() {
        List<String> names = new ArrayList<>();
        Stream.of(OrderStatus.values()).map(OrderStatus::label).forEach(names::add);
        Stream.of(StockStatus.values()).map(StockStatus::label).forEach(names::add);
        Stream.of(ReportPeriod.values()).map(ReportPeriod::label).forEach(names::add);
        Stream.of(ReportPeriod.values()).map(ReportPeriod::toString).forEach(names::add);
        Stream.of(InvalidDatabaseException.Reason.values()).map(InvalidDatabaseException.Reason::text).forEach(names::add);
        assertTranslated(names);
    }

    @Test
    void buttonsOfDialogsAlsoWhenTheLanguageChangesLater() throws Exception {
        Order order = new Order(7, 1, "Aigul", "2026-12-26", new BigDecimal("10.00"), OrderStatus.COMPLETED, 1);
        OrderDetails details = new OrderDetails(order,
                new Customer(1, "Aigul", "+996 555 000 001", null, null, "2026-12-26", false),
                List.of(new OrderItem(1, "Mouse", 1, new BigDecimal("10.00"))));

        List<List<String>> translated = onFx(() -> dialogButtons(details));
        assertEquals(List.of(List.of("«Save»", "«Cancel»"), List.of("«Create order»", "«Cancel»"),
                List.of("«Close»"), List.of("«Delete»", "«Cancel»")), translated);

        PseudoLanguage.backToEnglish();
        List<List<String>> english = onFx(() -> dialogButtons(details));
        assertEquals(List.of(List.of("Save", "Cancel"), List.of("Create order", "Cancel"),
                List.of("Close"), List.of("Delete", "Cancel")), english);
    }

    private List<List<String>> dialogButtons(OrderDetails details) {
        return List.of(
                buttons(new CategoryFormDialog(null, categories, null).dialog().getDialogPane()),
                buttons(new OrderFormDialog(null, orders, customers, products).dialog().getDialogPane()),
                buttons(new OrderDetailsDialog(null, details).dialog().getDialogPane()),
                buttons(Alerts.deleteConfirmation(null, "title", "message").getDialogPane()));
    }

    @Test
    void buttonsInTheRowsOfTables() throws Exception {
        List<String> texts = new ArrayList<>();
        runFx(() -> {
            TableView<String> table = new TableView<>();
            table.getItems().add("Laptops");
            TableColumn<String, String> actions = new TableColumn<>("Actions");
            table.getColumns().add(actions);
            RowActions.install(table, actions, item -> { }, item -> { });
            Parent root = table;
            new Scene(root, 600, 300);
            root.applyCss();
            root.layout();
            texts.add(FxTestSupport.rowButton(table, "edit-action", "Laptops"::equals).getText());
            texts.add(FxTestSupport.rowButton(table, "delete-action", "Laptops"::equals).getText());
        });
        assertEquals(List.of("«Edit»", "«Delete»"), texts);
    }

    @Test
    void messagesNextToTheFieldsOfForms() throws Exception {
        assertTranslated(refused(() -> products.save(null, new ProductInput("", null, "", "", ""))).fieldErrors().values());
        assertTranslated(refused(() -> products.save(null, new ProductInput("x", null, "a", "1.5", "-1"))).fieldErrors().values());
        assertTranslated(refused(() -> products.save(null,
                new ProductInput("y".repeat(200), null, "1.999", "99999999", "99999999"))).fieldErrors().values());
        assertTranslated(refused(() -> categories.create("", "d".repeat(500))).fieldErrors().values());
        assertTranslated(refused(() -> customers.save(null, new CustomerInput("", "", "a@b", "s".repeat(500)))).fieldErrors().values());
        assertTranslated(refused(() -> customers.save(null, new CustomerInput("x", "12", "", ""))).fieldErrors().values());
        assertTranslated(refused(() -> orders.newItem(null, "0", List.of())).fieldErrors().values());
        assertTranslated(refused(() -> orders.create(null, List.of())).fieldErrors().values());
        Category laptops = categories.create("Laptops", null);
        assertTranslated(refused(() -> categories.create("laptops", null)).fieldErrors().values());
        products.save(null, new ProductInput("Air 13", laptops.id(), "999.00", "3", "1"));
        assertTranslated(List.of(refused(() -> categories.delete(laptops.id())).getMessage()));
        assertTranslated(List.of(refused(() -> orders.cancel(999)).getMessage()));
    }

    @Test
    void messagesAboutTheDatabase() {
        Database missing = new Database(tempDir.resolve("no-tables.db"));
        assertTranslated(List.of(
                assertThrows(DataAccessException.class, () -> new CategoryDao(missing).findAll()).getMessage(),
                assertThrows(DataAccessException.class, () -> new ProductDao(missing).search("", null)).getMessage(),
                assertThrows(DataAccessException.class, () -> customerDao(missing).search("")).getMessage(),
                assertThrows(DataAccessException.class, () -> new OrderDao(missing).search("", null, null)).getMessage()));
    }
}
