package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Navigator;

/** Loads every FXML screen through the real Navigator to catch broken fx:id / controller wiring. */
class ScreensSmokeTest {

    @TempDir static Path tempDir;
    private static Scene scene;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
        Database db = new Database(tempDir.resolve("smoke.db"));
        AppContext.initialize(db);
        try (Connection c = db.getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO categories(name) VALUES ('Audio')");
            st.execute("INSERT INTO products(name, category_id, price, quantity, created_at) "
                    + "VALUES ('Headphones', 1, 99.5, 1, '2026-12-01')");
        }
        scene = onFx(() -> new Scene(new StackPane(), 1240, 780));
        Navigator.init(scene);
    }

    @AfterAll
    static void cleanup() {
        Session.clear();
    }

    @Test
    void authDashboardProductsCategoriesCustomersOrdersReportsAndSettingsScreensLoad() throws Exception {
        Parent first = onFx(() -> { Navigator.showStart(); return scene.getRoot(); });
        assertNotNull(first.lookup("#confirmField"), "first run must open registration");

        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
        Parent login = onFx(() -> { Navigator.showStart(); return scene.getRoot(); });
        assertNotNull(login.lookup("#loginButton"), "existing user must open login");

        AppContext.auth().login("admin", "password1".toCharArray());
        Parent main = onFx(() -> { Navigator.showMain(); return scene.getRoot(); });
        assertEquals("admin", ((Label) main.lookup("#userNameLabel")).getText());

        // Dashboard data is loaded on a background thread; wait until the card shows the real count.
        long deadline = System.currentTimeMillis() + 10_000;
        String products = "";
        String lowStock = "";
        while (System.currentTimeMillis() < deadline && !"1".equals(products)) {
            Thread.sleep(100);
            products = onFx(() -> pageNode(main, "#productsValue", Label.class).getText());
            lowStock = onFx(() -> pageNode(main, "#lowStockValue", Label.class).getText());
        }
        assertEquals("1", products);
        assertEquals("1", lowStock);

        // The sidebar opens the real Products module.
        Parent productsPage = onFx(() -> {
            ((ToggleButton) main.lookup("#navProducts")).fire();
            return (Parent) ((StackPane) main.lookup("#contentHost")).getChildren().get(0);
        });
        TableView<?> table = (TableView<?>) productsPage.lookup("#productTable");
        assertNotNull(table, "Products page must contain the product table");
        assertEquals(1, (int) onFx(() -> table.getItems().size()));

        // The same for Categories, which also shows how many products each category holds.
        Parent categoriesPage = onFx(() -> {
            ((ToggleButton) main.lookup("#navCategories")).fire();
            return (Parent) ((StackPane) main.lookup("#contentHost")).getChildren().get(0);
        });
        TableView<?> categoryTable = (TableView<?>) categoriesPage.lookup("#categoryTable");
        assertNotNull(categoryTable, "Categories page must contain the category table");
        assertEquals(new CategorySummary(new Category(1, "Audio", null), 1),
                onFx(() -> categoryTable.getItems().get(0)));

        // Customers: a customer saved with the key derived at the login above is listed with its plain phone.
        Customer aigul = AppContext.customers().save(null, new CustomerInput("Aigul Bekova", "+996 555 123 456", null, null));
        Parent customersPage = onFx(() -> {
            ((ToggleButton) main.lookup("#navCustomers")).fire();
            return (Parent) ((StackPane) main.lookup("#contentHost")).getChildren().get(0);
        });
        TableView<?> customerTable = (TableView<?>) customersPage.lookup("#customerTable");
        assertNotNull(customerTable, "Customers page must contain the customer table");
        assertEquals("+996 555 123 456", onFx(() -> ((Customer) customerTable.getItems().get(0)).phone()));

        // Orders: the sidebar opens the real Orders module, which lists an order saved through the service.
        Product headphones = AppContext.products().search("", null).get(0);
        Order order = AppContext.orders().create(aigul.id(),
                List.of(new OrderItem(headphones.id(), headphones.name(), 1, headphones.price())));
        Parent ordersPage = onFx(() -> {
            ((ToggleButton) main.lookup("#navOrders")).fire();
            return (Parent) ((StackPane) main.lookup("#contentHost")).getChildren().get(0);
        });
        TableView<?> orderTable = (TableView<?>) ordersPage.lookup("#orderTable");
        assertNotNull(orderTable, "Orders page must contain the order table");
        assertEquals(order, onFx(() -> orderTable.getItems().get(0)));

        // Reports: the sidebar opens the real Reports page, which counts that order as a sale of the last 30 days.
        onFx(() -> {
            ((ToggleButton) main.lookup("#navReports")).fire();
            return null;
        });
        deadline = System.currentTimeMillis() + 10_000;
        String completed = "";
        String revenue = "";
        while (System.currentTimeMillis() < deadline && !"1".equals(completed)) {
            Thread.sleep(100);
            completed = onFx(() -> pageNode(main, "#completedOrdersValue", Label.class).getText());
            revenue = onFx(() -> pageNode(main, "#revenueValue", Label.class).getText());
        }
        assertEquals("1", completed);
        assertEquals("$99.50", revenue);

        // Settings: the sidebar opens the real page with its two actions.
        onFx(() -> {
            ((ToggleButton) main.lookup("#navSettings")).fire();
            return null;
        });
        assertEquals("Create Backup", onFx(() -> pageNode(main, "#backupButton", Button.class).getText()));
        assertEquals("Restore Backup", onFx(() -> pageNode(main, "#restoreButton", Button.class).getText()));

        // Back on the dashboard, the new customer and the order are counted.
        onFx(() -> {
            ((ToggleButton) main.lookup("#navDashboard")).fire();
            return null;
        });
        deadline = System.currentTimeMillis() + 10_000;
        String customers = "";
        String orders = "";
        while (System.currentTimeMillis() < deadline && !("1".equals(customers) && "1".equals(orders))) {
            Thread.sleep(100);
            customers = onFx(() -> pageNode(main, "#customersValue", Label.class).getText());
            orders = onFx(() -> pageNode(main, "#ordersValue", Label.class).getText());
        }
        assertEquals("1", customers);
        assertEquals("1", orders);
    }

    /**
     * The dashboard, Reports and Settings pages are ScrollPanes; their content is only in the scene graph after
     * skinning, so read it directly.
     */
    private static <T> T pageNode(Parent main, String id, Class<T> type) {
        StackPane host = (StackPane) main.lookup("#contentHost");
        ScrollPane page = (ScrollPane) host.getChildren().get(0);
        return type.cast(page.getContent().lookup(id));
    }
}
