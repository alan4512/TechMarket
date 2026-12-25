package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.model.StockStatus;

class ProductServiceTest {

    @TempDir Path tempDir;
    private Database database;
    private ProductService service;
    private Category laptops;

    @BeforeEach
    void setUp() throws ValidationException {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        service = new ProductService(new ProductDao(database));
        laptops = new CategoryService(new CategoryDao(database)).create("Laptops", null);
    }

    private ProductInput input(String name, Long categoryId, String price, String quantity, String minStock) {
        return new ProductInput(name, categoryId, price, quantity, minStock);
    }

    private Map<String, String> errorsFor(ProductInput input) {
        return assertThrows(ValidationException.class, () -> service.save(null, input)).fieldErrors();
    }

    /** A customer for orders made through {@code db}, inserted with PreparedStatement. @return its id */
    private static long customerIn(Database db) throws SQLException {
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO customers (name, created_at) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "Aida");
            ps.setString(2, "2026-12-25");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }

    private static OrderItem line(Product product, int quantity) {
        return new OrderItem(product.id(), product.name(), quantity, product.price());
    }

    /** Another copy of the app, with its own connections, sells {@code quantity} of the product. @return the order */
    private long sellInAnotherCopy(Product product, int quantity) throws SQLException {
        Database other = new Database(database.file());
        return new OrderDao(other).create(customerIn(other), List.of(line(product, quantity)), "2026-12-25");
    }

    @Test
    void createReturnsStoredProductWithCategoryName() throws ValidationException {
        Product p = service.save(null, input("  MacBook Air 13 ", laptops.id(), "1199,99", "3", "5"));
        assertTrue(p.id() > 0);
        assertEquals("MacBook Air 13", p.name());
        assertEquals("Laptops", p.categoryName());
        assertEquals(new BigDecimal("1199.99"), p.price());
        assertEquals(StockStatus.LOW_STOCK, p.stockStatus());
    }

    @Test
    void emptyFormReportsEveryField() {
        Map<String, String> errors = errorsFor(input("", null, "", "", ""));
        assertEquals("Product name is required", errors.get(ProductService.NAME));
        assertEquals("Choose a category", errors.get(ProductService.CATEGORY));
        assertEquals("Price is required", errors.get(ProductService.PRICE));
        assertEquals("Quantity is required", errors.get(ProductService.QUANTITY));
        assertEquals("Minimum stock is required", errors.get(ProductService.MIN_STOCK));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "abc        | Price must be a number, for example 1199.99",
        "1e3        | Price must be a number, for example 1199.99",
        "1,199.99   | Price must be a number, for example 1199.99",
        "0          | Price must be greater than 0",
        "-5         | Price must be greater than 0",
        "10.999     | Price can have at most 2 decimal places",
        "1000000.01 | Price cannot exceed 1,000,000"})
    void invalidPrices(String price, String message) {
        assertEquals(message, errorsFor(input("Laptop", laptops.id(), price, "1", "1")).get(ProductService.PRICE));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "1.5                  | Quantity must be a whole number",
        "ten                  | Quantity must be a whole number",
        "-1                   | Quantity cannot be negative",
        "1000001              | Quantity cannot exceed 1,000,000",
        "99999999999999999999 | Quantity cannot exceed 1,000,000"})
    void invalidQuantities(String quantity, String message) {
        assertEquals(message, errorsFor(input("Laptop", laptops.id(), "10", quantity, "1")).get(ProductService.QUANTITY));
    }

    @Test
    void invalidMinimumStock() {
        assertEquals("Minimum stock cannot be negative",
                errorsFor(input("Laptop", laptops.id(), "10", "1", "-3")).get(ProductService.MIN_STOCK));
    }

    @Test
    void acceptedBoundaryValues() throws ValidationException {
        Product p = service.save(null, input("Cable", laptops.id(), "1000000", "0", "0"));
        assertEquals(new BigDecimal("1000000.00"), p.price());
        assertEquals(StockStatus.OUT_OF_STOCK, p.stockStatus());
        assertEquals(new BigDecimal("0.01"), service.save(null, input("Sticker", laptops.id(), "0.01", "1", "0")).price());
    }

    @Test
    void nameRules() throws ValidationException {
        assertEquals("Name must be at least 2 characters",
                errorsFor(input("X", laptops.id(), "10", "1", "1")).get(ProductService.NAME));
        assertEquals("Name must be at most 100 characters",
                errorsFor(input("x".repeat(101), laptops.id(), "10", "1", "1")).get(ProductService.NAME));
        service.save(null, input("Наушники Sony", laptops.id(), "349", "2", "5"));
        assertEquals("A product with this name already exists",
                errorsFor(input("НАУШНИКИ SONY", laptops.id(), "10", "1", "1")).get(ProductService.NAME));
    }

    @Test
    void updateKeepsIdAndMayKeepItsOwnName() throws ValidationException {
        Product created = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        Product updated = service.save(created, input("ThinkPad X1", laptops.id(), "1399.50", "0", "5"));
        assertEquals(created.id(), updated.id());
        assertEquals(new BigDecimal("1399.50"), updated.price());
        assertEquals(StockStatus.OUT_OF_STOCK, updated.stockStatus());
    }

    @Test
    void updatingDeletedProductGivesGeneralError() throws ValidationException {
        Product created = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        service.delete(created.id());
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.save(created, input("ThinkPad X1", laptops.id(), "1499", "20", "5")));
        assertTrue(e.fieldErrors().isEmpty());
        assertNotEquals("", e.getMessage());
        assertEquals(e.getMessage(), assertThrows(ValidationException.class, () -> service.find(created.id()))
                .getMessage(), "the edit form cannot be opened for it either");
    }

    @Test
    void anOrderMadeWhileTheEditFormWasOpenIsNotOverwritten() throws Exception {
        Product loaded = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5")); // form shows 20
        sellInAnotherCopy(loaded, 2);

        ProductService.StockChangedException e = assertThrows(ProductService.StockChangedException.class,
                () -> service.save(loaded, input("ThinkPad X1", laptops.id(), "1399", "20", "5")));
        assertEquals(Map.of(
                ProductService.STOCK_CHANGED, "The stock changed from 20 to 18 while this form was open, for example "
                        + "because of an order. Nothing was saved. The quantity now shows the current stock; click "
                        + "Save again to save your changes with it.",
                ProductService.QUANTITY, "Changed from 20 to 18 meanwhile"), e.fieldErrors());
        assertEquals(18, e.current().quantity());
        Product now = service.find(loaded.id());
        assertEquals(18, now.quantity(), "the order's 2 were not put back by the form");
        assertEquals(new BigDecimal("1499.00"), now.price(), "and nothing else was saved either");

        Product saved = service.save(e.current(), input("ThinkPad X1", laptops.id(), "1399", "18", "5"));
        assertEquals(new BigDecimal("1399.00"), saved.price());
        assertEquals(18, saved.quantity());
    }

    @Test
    void aQuantityEnteredWhileTheStockChangedIsNotSavedWhetherTheStockWentDownOrUp() throws Exception {
        Product loaded = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        long order = sellInAnotherCopy(loaded, 2); // 20 -> 18 while the form shows 20 and the user enters 25

        ProductService.StockChangedException down = assertThrows(ProductService.StockChangedException.class,
                () -> service.save(loaded, input("ThinkPad X1", laptops.id(), "1499", "25", "5")));
        assertEquals("The stock changed from 20 to 18 while this form was open, for example because of an order. "
                + "Nothing was saved. The quantity now shows the current stock instead of the 25 you entered; "
                + "check it and click Save again.", down.fieldErrors().get(ProductService.STOCK_CHANGED));
        assertEquals(18, service.find(loaded.id()).quantity());

        // The form now compares with 18; meanwhile the order is cancelled in another copy and its 2 come back.
        new OrderDao(new Database(database.file())).cancel(order);
        ProductService.StockChangedException up = assertThrows(ProductService.StockChangedException.class,
                () -> service.save(down.current(), input("ThinkPad X1", laptops.id(), "1499", "25", "5")));
        assertEquals("Changed from 18 to 20 meanwhile", up.fieldErrors().get(ProductService.QUANTITY));
        assertEquals(20, service.find(loaded.id()).quantity(), "the 2 returned by the cancellation are not lost");

        assertEquals(25, service.save(up.current(), input("ThinkPad X1", laptops.id(), "1499", "25", "5")).quantity(),
                "saved once the form has shown the current stock");
    }

    @Test
    void aFormSaveAndAnOrderAtTheSameMomentNeverLoseTheOrder() throws Exception {
        Product thinkPad = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "100", "5"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 1; round <= 20; round++) {
                Product loaded = service.find(thinkPad.id()); // the edit form opens
                String restocked = String.valueOf(loaded.quantity() + 10);
                CyclicBarrier start = new CyclicBarrier(2);
                // The form and the order each run in their own copy of the app, with their own connections.
                Future<Boolean> form = pool.submit(() -> {
                    ProductService window = new ProductService(new ProductDao(new Database(database.file())));
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        window.save(loaded, input("ThinkPad X1", laptops.id(), "1499", restocked, "5"));
                        return true;
                    } catch (ProductService.StockChangedException e) {
                        return false;
                    }
                });
                Future<Long> order = pool.submit(() -> {
                    Database own = new Database(database.file());
                    long customer = customerIn(own);
                    OrderDao orders = new OrderDao(own);
                    start.await(10, TimeUnit.SECONDS);
                    return orders.create(customer, List.of(line(loaded, 2)), "2026-12-25");
                });
                boolean saved = form.get(30, TimeUnit.SECONDS);
                order.get(30, TimeUnit.SECONDS);
                // Either the form was saved first and the order took 2 from its quantity, or the order came first
                // and the form was refused. Never the form's quantity written over the order.
                int expected = saved ? loaded.quantity() + 10 - 2 : loaded.quantity() - 2;
                assertEquals(expected, service.find(thinkPad.id()).quantity(), "round " + round + ", saved: " + saved);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void deletedCategoryIsReportedOnCategoryField() {
        Map<String, String> errors = errorsFor(input("Laptop", 999L, "10", "1", "1"));
        assertEquals("The selected category no longer exists", errors.get(ProductService.CATEGORY));
    }

    @Test
    void productInOrdersCannotBeDeleted() throws Exception {
        Product p = service.save(null, input("MacBook Air 13", laptops.id(), "1199.99", "3", "5"));
        try (Connection c = database.getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO customers(name, created_at) VALUES ('Aida', '2026-12-25')");
            st.execute("INSERT INTO orders(customer_id, order_date, total) VALUES (1, '2026-12-25', 1199.99)");
            st.execute("INSERT INTO order_items(order_id, product_id, quantity, unit_price) VALUES (1, " + p.id() + ", 1, 1199.99)");
        }
        ValidationException e = assertThrows(ValidationException.class, () -> service.delete(p.id()));
        assertEquals("This product is part of existing orders, so it cannot be deleted.", e.getMessage());
        assertEquals(1, service.search("", null).size());
    }

    @Test
    void searchDelegatesNameAndCategory() throws ValidationException, SQLException {
        service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        service.save(null, input("MacBook Air 13", laptops.id(), "1199.99", "3", "5"));
        assertEquals(1, service.search("think", laptops.id()).size());
        assertEquals(2, service.search(" ", null).size());
    }
}
