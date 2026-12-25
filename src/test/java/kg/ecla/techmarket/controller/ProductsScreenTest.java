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
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Products page (FXML + controller + services + SQLite) on the JavaFX thread.
 * Modal dialogs are replaced by {@link FakeDialogs}; the dialogs themselves are tested in ProductFormDialogTest.
 */
class ProductsScreenTest {

    @TempDir Path tempDir;
    private Parent page;
    private ProductsController controller;
    private ProductService products;
    private Category phones;
    private final FakeDialogs dialogs = new FakeDialogs();

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        AppContext.initialize(new Database(tempDir.resolve("products.db")));
        products = AppContext.products();
        Category laptops = AppContext.categories().create("Laptops", null);
        phones = AppContext.categories().create("Phones", null);
        products.save(null, new ProductInput("MacBook Air 13", laptops.id(), "1199.99", "3", "5"));
        products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        products.save(null, new ProductInput("iPhone 16", phones.id(), "899", "0", "5"));
        FXMLLoader loader = Navigator.loader("products.fxml");
        page = onFx(() -> Navigator.load(loader));
        controller = loader.getController();
        controller.setDialogs(dialogs);
    }

    @SuppressWarnings("unchecked")
    private TableView<Product> table() {
        return (TableView<Product>) page.lookup("#productTable");
    }

    private List<String> rowNames() throws Exception {
        return onFx(() -> table().getItems().stream().map(Product::name).toList());
    }

    private Product row(String name) throws Exception {
        return onFx(() -> table().getItems().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow());
    }

    private String text(String id) throws Exception {
        return onFx(() -> ((Label) page.lookup(id)).getText());
    }

    private String placeholder() throws Exception {
        return onFx(() -> ((Label) table().getPlaceholder()).getText());
    }

    /** Another copy of the app, with its own connections to the same file. */
    private Database anotherCopy() {
        return new Database(tempDir.resolve("products.db"));
    }

    /** Another copy of the app sells {@code quantity} of the product. */
    private void sellInAnotherCopy(Product product, int quantity) throws Exception {
        Database other = anotherCopy();
        long customer;
        try (Connection c = other.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO customers (name, created_at) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "Aida");
            ps.setString(2, "2026-12-25");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                customer = keys.getLong(1);
            }
        }
        new OrderDao(other).create(customer,
                List.of(new OrderItem(product.id(), product.name(), quantity, product.price())), "2026-12-25");
    }

    @Test
    void tableShowsProductsWithCategoryPriceAndStatus() throws Exception {
        assertEquals(List.of("iPhone 16", "MacBook Air 13", "ThinkPad X1"), rowNames());
        assertEquals("Phones", row("iPhone 16").categoryName());
        assertEquals(StockStatus.OUT_OF_STOCK, row("iPhone 16").stockStatus());
        assertEquals(StockStatus.LOW_STOCK, row("MacBook Air 13").stockStatus());
        assertEquals(StockStatus.IN_STOCK, row("ThinkPad X1").stockStatus());
        assertEquals("3 products", text("#countLabel"));
        assertFalse(onFx(() -> page.lookup("#clearFiltersLink").isVisible()));
    }

    @Test
    void sortingByPriceIsNumericNotAlphabetical() throws Exception {
        // As text, "$1,199.99" < "$1,499.00" < "$899.00"; as numbers 899 comes first.
        runFx(() -> {
            TableColumn<Product, ?> price = table().getColumns().stream()
                    .filter(c -> c.getText().equals("Price")).findFirst().orElseThrow();
            price.setSortType(TableColumn.SortType.ASCENDING);
            table().getSortOrder().setAll(List.of(price));
        });
        assertEquals(List.of("iPhone 16", "MacBook Air 13", "ThinkPad X1"), rowNames());
        runFx(() -> table().getSortOrder().get(0).setSortType(TableColumn.SortType.DESCENDING));
        assertEquals(List.of("ThinkPad X1", "MacBook Air 13", "iPhone 16"), rowNames());
    }

    @Test
    void searchFiltersWhileTypingIgnoringCase() throws Exception {
        runFx(() -> ((TextField) page.lookup("#searchField")).setText("MACBOOK"));
        assertEquals(List.of("MacBook Air 13"), rowNames());
        assertEquals("1 product", text("#countLabel"));
        assertTrue(onFx(() -> page.lookup("#clearFiltersLink").isVisible()));

        runFx(() -> ((TextField) page.lookup("#searchField")).setText("no such product"));
        assertEquals(List.of(), rowNames());
        assertEquals("No products match your search.", placeholder());
    }

    @Test
    void categoryFilterAndClearFilters() throws Exception {
        @SuppressWarnings("unchecked")
        ComboBox<Category> filter = (ComboBox<Category>) page.lookup("#categoryFilter");
        assertEquals(List.of("All categories", "Laptops", "Phones"),
                onFx(() -> filter.getItems().stream().map(Category::name).toList()));

        runFx(() -> filter.setValue(filter.getItems().get(2)));
        assertEquals(List.of("iPhone 16"), rowNames());

        runFx(() -> ((TextField) page.lookup("#searchField")).setText("think"));
        assertEquals(List.of(), rowNames(), "search and category filter are combined");

        runFx(() -> ((Hyperlink) page.lookup("#clearFiltersLink")).fire());
        assertEquals(3, rowNames().size());
        assertEquals("All categories", onFx(() -> filter.getValue().name()));
        assertEquals("", onFx(() -> ((TextField) page.lookup("#searchField")).getText()));
    }

    @Test
    void addRefreshesTableSelectsNewProductAndConfirms() throws Exception {
        dialogs.nextResult = () -> products.save(null, new ProductInput("Galaxy S25", phones.id(), "799", "12", "5"));
        runFx(() -> ((Button) page.lookup("#addButton")).fire());

        assertEquals(null, dialogs.lastEdited, "Add opens an empty form");
        assertEquals(List.of("Galaxy S25", "iPhone 16", "MacBook Air 13", "ThinkPad X1"), rowNames());
        assertEquals("Galaxy S25", onFx(() -> table().getSelectionModel().getSelectedItem().name()));
        assertEquals("Product \"Galaxy S25\" added", text("#statusLabel"));
        assertEquals("4 products", text("#countLabel"));
    }

    @Test
    void cancelledFormChangesNothing() throws Exception {
        dialogs.nextResult = () -> null;
        runFx(() -> ((Button) page.lookup("#addButton")).fire());
        assertEquals(3, rowNames().size());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void rowButtonsEditAndDeleteTheirOwnProduct() throws Exception {
        // Table cells only exist after CSS and layout, so attach the page to a (never shown) scene.
        runFx(() -> {
            new Scene(page, 1240, 780);
            page.applyCss();
            page.layout();
        });
        Product thinkPad = row("ThinkPad X1");
        dialogs.nextResult = () -> products.save(dialogs.lastEdited,
                new ProductInput("ThinkPad X1", thinkPad.categoryId(), "1499", "2", "5"));
        runFx(() -> rowButton("edit-action", "ThinkPad X1").fire());
        assertEquals(thinkPad, dialogs.lastEdited, "Edit opens the form for that row's product, read again");
        assertEquals(StockStatus.LOW_STOCK, row("ThinkPad X1").stockStatus());
        assertEquals("Product \"ThinkPad X1\" updated", text("#statusLabel"));

        runFx(() -> page.layout());
        dialogs.confirm = true;
        runFx(() -> rowButton("delete-action", "iPhone 16").fire());
        assertEquals("iPhone 16", dialogs.lastConfirmed.name());
        assertEquals(List.of("MacBook Air 13", "ThinkPad X1"), rowNames());
    }

    @Test
    void editOpensTheFormWithTheStockAsItIsNowNotAsTheTableLoadedIt() throws Exception {
        Product inTable = row("ThinkPad X1");
        sellInAnotherCopy(inTable, 2); // after the table was loaded
        dialogs.nextResult = () -> null; // the form is closed without saving
        runFx(() -> controller.edit(inTable));
        assertEquals(20, inTable.quantity());
        assertEquals(18, dialogs.lastEdited.quantity(), "the form starts with the current stock");
    }

    @Test
    void editingAProductDeletedInAnotherCopyIsReportedInsteadOfOpeningTheForm() throws Exception {
        Product iPhone = row("iPhone 16");
        new ProductService(new ProductDao(anotherCopy())).delete(iPhone.id());
        runFx(() -> controller.edit(iPhone));
        assertNull(dialogs.lastEdited, "no form was opened");
        assertEquals(List.of("This product no longer exists. It may have been deleted."), dialogs.errors);
        assertEquals(List.of("MacBook Air 13", "ThinkPad X1"), rowNames(), "the table was read again");
    }

    @Test
    void deleteNeedsConfirmation() throws Exception {
        Product iPhone = row("iPhone 16");
        dialogs.confirm = false;
        runFx(() -> controller.delete(iPhone));
        assertEquals(3, rowNames().size());
        assertEquals(3, products.search("", null).size());

        dialogs.confirm = true;
        runFx(() -> controller.delete(iPhone));
        assertEquals(List.of("MacBook Air 13", "ThinkPad X1"), rowNames());
        assertTrue(products.search("iphone", null).isEmpty(), "row is deleted from the database");
        assertEquals("Product \"iPhone 16\" deleted", text("#statusLabel"));
    }

    @Test
    void productUsedInAnOrderShowsErrorInsteadOfDeleting() throws Exception {
        Product macBook = row("MacBook Air 13");
        try (Connection c = AppContext.database().getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO customers(name, created_at) VALUES ('Aida', '2026-12-25')");
            st.execute("INSERT INTO orders(customer_id, order_date, total) VALUES (1, '2026-12-25', 1199.99)");
            st.execute("INSERT INTO order_items(order_id, product_id, quantity, unit_price) VALUES (1, "
                    + macBook.id() + ", 1, 1199.99)");
        }
        dialogs.confirm = true;
        runFx(() -> controller.delete(macBook));
        assertEquals(List.of("This product is part of existing orders, so it cannot be deleted."), dialogs.errors);
        assertEquals(3, rowNames().size());
    }

    @Test
    void emptyDatabaseShowsHelpfulPlaceholder() throws Exception {
        for (Product p : products.search("", null)) {
            products.delete(p.id());
        }
        runFx(() -> ((TextField) page.lookup("#searchField")).setText(""));
        runFx(() -> ((TextField) page.lookup("#searchField")).setText("x"));
        runFx(() -> ((TextField) page.lookup("#searchField")).clear());
        assertEquals(List.of(), rowNames());
        assertEquals("No products yet. Click \"Add product\" to create the first one.", placeholder());
        assertEquals("0 products", text("#countLabel"));
    }

    /** Finds the Edit/Delete button rendered in the row of the given product. */
    private Button rowButton(String styleClass, String productName) {
        return FxTestSupport.rowButton(table(), styleClass,
                item -> item instanceof Product p && p.name().equals(productName));
    }

    /** Records what the page asked for and answers with prepared results. */
    private static final class FakeDialogs implements ProductsController.Dialogs {
        Callable<Product> nextResult;
        Product lastEdited;
        Product lastConfirmed;
        boolean confirm;
        final List<String> errors = new ArrayList<>();

        @Override
        public Optional<Product> editProduct(Product product) {
            lastEdited = product;
            try {
                return Optional.ofNullable(nextResult == null ? null : nextResult.call());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean confirmDelete(Product product) {
            lastConfirmed = product;
            return confirm;
        }

        @Override
        public void showError(String message) {
            errors.add(message);
        }
    }
}
