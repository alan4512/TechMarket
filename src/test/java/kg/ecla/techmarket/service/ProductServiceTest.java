package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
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
        Product updated = service.save(created.id(), input("ThinkPad X1", laptops.id(), "1399.50", "0", "5"));
        assertEquals(created.id(), updated.id());
        assertEquals(new BigDecimal("1399.50"), updated.price());
        assertEquals(StockStatus.OUT_OF_STOCK, updated.stockStatus());
    }

    @Test
    void updatingDeletedProductGivesGeneralError() throws ValidationException {
        Product created = service.save(null, input("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        service.delete(created.id());
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.save(created.id(), input("ThinkPad X1", laptops.id(), "1499", "20", "5")));
        assertTrue(e.fieldErrors().isEmpty());
        assertNotEquals("", e.getMessage());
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
