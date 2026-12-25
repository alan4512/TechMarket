package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;

class ProductDaoTest {

    @TempDir Path tempDir;
    private Database database;
    private ProductDao dao;
    private long laptops;
    private long phones;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        dao = new ProductDao(database);
        CategoryDao categories = new CategoryDao(database);
        laptops = categories.insert(new Category(0, "Laptops", null));
        phones = categories.insert(new Category(0, "Phones", null));
    }

    private long insert(String name, long categoryId, String price, int quantity) {
        return dao.insert(new Product(0, name, categoryId, null, new BigDecimal(price), quantity, 5, "2026-12-25"));
    }

    private static List<String> names(List<Product> products) {
        return products.stream().map(Product::name).toList();
    }

    /** Another copy of the app, with its own connections, sells {@code quantity} of the product. */
    private void sellInAnotherCopy(long productId, int quantity) throws SQLException {
        Database other = new Database(database.file());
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
        Product product = new ProductDao(other).findById(productId).orElseThrow();
        new OrderDao(other).create(customer,
                List.of(new OrderItem(productId, product.name(), quantity, product.price())), "2026-12-25");
    }

    @Test
    void insertAndFindByIdJoinsCategoryAndKeepsExactPrice() {
        long id = insert("MacBook Air 13", laptops, "1199.99", 3);
        Product p = dao.findById(id).orElseThrow();
        assertEquals("MacBook Air 13", p.name());
        assertEquals("Laptops", p.categoryName());
        assertEquals(new BigDecimal("1199.99"), p.price());
        assertEquals(3, p.quantity());
        assertEquals(5, p.lowStockThreshold());
        assertEquals("2026-12-25", p.createdAt());
    }

    @Test
    void updateChangesEditableColumnsButNotCreationDate() {
        long id = insert("MacBook Air 13", laptops, "1199.99", 3);
        boolean updated = dao.update(new Product(id, "MacBook Air 15", phones, null, new BigDecimal("1499.00"),
                10, 2, "1999-01-01"), 3);
        assertTrue(updated);
        Product p = dao.findById(id).orElseThrow();
        assertEquals("MacBook Air 15", p.name());
        assertEquals("Phones", p.categoryName());
        assertEquals(new BigDecimal("1499.00"), p.price());
        assertEquals(10, p.quantity());
        assertEquals(2, p.lowStockThreshold());
        assertEquals("2026-12-25", p.createdAt());
        assertFalse(dao.update(new Product(999, "Ghost", laptops, null, BigDecimal.ONE, 1, 1, "2026-12-25"), 1));
    }

    @Test
    void anOrderMadeAfterTheFormLoadedTheProductIsNotOverwritten() throws Exception {
        long id = insert("ThinkPad X1", laptops, "1499.00", 20);
        Product loaded = dao.findById(id).orElseThrow(); // the edit form opens and shows 20

        sellInAnotherCopy(id, 2);
        Product afterOrder = dao.findById(id).orElseThrow();
        assertEquals(18, afterOrder.quantity());

        // The form saves a new name and price with the quantity it showed.
        Product edited = new Product(id, "ThinkPad X1 Carbon", laptops, null, new BigDecimal("1399.00"), 20, 5,
                loaded.createdAt());
        ProductDao.StockChangedException e = assertThrows(ProductDao.StockChangedException.class,
                () -> dao.update(edited, loaded.quantity()));
        assertEquals(20, e.loadedQuantity());
        assertEquals(afterOrder, e.current(), "the product as the order left it");
        assertEquals(afterOrder, dao.findById(id).orElseThrow(), "nothing was written: not the stock, name or price");

        // Compared with the stock the form shows now, the same edit is saved, and the order's 2 stay sold.
        Product again = new Product(id, "ThinkPad X1 Carbon", laptops, null, new BigDecimal("1399.00"), 18, 5,
                loaded.createdAt());
        assertTrue(dao.update(again, e.current().quantity()));
        Product saved = dao.findById(id).orElseThrow();
        assertEquals("ThinkPad X1 Carbon", saved.name());
        assertEquals(new BigDecimal("1399.00"), saved.price());
        assertEquals(18, saved.quantity());
    }

    @Test
    void deleteRemovesRow() {
        long id = insert("MacBook Air 13", laptops, "1199.99", 3);
        assertTrue(dao.delete(id));
        assertTrue(dao.findById(id).isEmpty());
        assertFalse(dao.delete(id));
    }

    @Test
    void searchIsCaseInsensitiveIncludingCyrillicAndSortedByName() {
        insert("ThinkPad X1", laptops, "1499", 20);
        insert("macbook Air 13", laptops, "1199.99", 3);
        insert("Наушники Sony WH-1000XM5", phones, "349", 2);
        assertEquals(List.of("macbook Air 13", "ThinkPad X1", "Наушники Sony WH-1000XM5"), names(dao.search("", null)));
        assertEquals(List.of("macbook Air 13"), names(dao.search("MACBOOK", null)));
        assertEquals(List.of("Наушники Sony WH-1000XM5"), names(dao.search("наушники", null)));
        assertEquals(List.of("ThinkPad X1"), names(dao.search("  pad  ", null)));
    }

    @Test
    void likeWildcardsInSearchAreMatchedLiterally() {
        insert("USB-C cable 100% copper", phones, "9.99", 50);
        insert("Charger_65W", phones, "29.99", 50);
        insert("Mouse", phones, "19.99", 50);
        assertEquals(List.of("USB-C cable 100% copper"), names(dao.search("%", null)));
        assertEquals(List.of("Charger_65W"), names(dao.search("_", null)));
    }

    @Test
    void filterByCategoryAndCombineWithSearch() {
        insert("ThinkPad X1", laptops, "1499", 20);
        insert("MacBook Air 13", laptops, "1199.99", 3);
        insert("iPhone 16", phones, "899", 0);
        assertEquals(List.of("iPhone 16"), names(dao.search(null, phones)));
        assertEquals(List.of("MacBook Air 13", "ThinkPad X1"), names(dao.search("", laptops)));
        assertEquals(List.of("ThinkPad X1"), names(dao.search("think", laptops)));
        assertTrue(dao.search("think", phones).isEmpty());
    }

    @Test
    void existsByNameIgnoresCaseAndTheProductBeingEdited() {
        long id = insert("Наушники Sony", phones, "349", 2);
        assertTrue(dao.existsByName("НАУШНИКИ SONY", 0));
        assertFalse(dao.existsByName("наушники sony", id));
        assertFalse(dao.existsByName("Something else", 0));
    }

    @Test
    void unknownCategoryIsRejectedByForeignKey() {
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class,
                () -> insert("Orphan", 999, "10", 1));
        assertEquals(ConstraintViolationException.Type.FOREIGN_KEY, e.type());
    }

    @Test
    void productInAnOrderCannotBeDeleted() throws SQLException {
        long id = insert("MacBook Air 13", laptops, "1199.99", 3);
        try (Connection c = database.getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO customers(name, created_at) VALUES ('Aida', '2026-12-25')");
            st.execute("INSERT INTO orders(customer_id, order_date, total) VALUES (1, '2026-12-25', 1199.99)");
            st.execute("INSERT INTO order_items(order_id, product_id, quantity, unit_price) VALUES (1, " + id + ", 1, 1199.99)");
        }
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class, () -> dao.delete(id));
        assertEquals(ConstraintViolationException.Type.FOREIGN_KEY, e.type());
        assertTrue(dao.findById(id).isPresent());
    }
}
