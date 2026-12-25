package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;

/** Orders in SQLite: the JOINs, the transactions with the stock, rollback, foreign keys and constraints. */
class OrderDaoTest {

    private static final String TODAY = "2026-12-25";
    private static final int THREADS = 8;

    @TempDir Path tempDir;
    private Database database;
    private OrderDao dao;
    private ExecutorService pool;
    private long aigul;
    private long bakyt;
    private long laptop;
    private long mouse;
    private long cable;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database(tempDir.resolve("orders.db"));
        database.initSchema();
        dao = new OrderDao(database);
        pool = Executors.newFixedThreadPool(THREADS);
        long category = insert("INSERT INTO categories (name) VALUES (?)", "Electronics");
        String product = "INSERT INTO products (name, category_id, price, quantity, created_at) VALUES (?, ?, ?, ?, ?)";
        laptop = insert(product, "Laptop", category, 1199.99, 5, TODAY);
        mouse = insert(product, "Mouse", category, 25.5, 10, TODAY);
        cable = insert(product, "Cable", category, 9.99, 0, TODAY);
        aigul = insert("INSERT INTO customers (name, created_at) VALUES (?, ?)", "Айгуль Бекова", TODAY);
        bakyt = insert("INSERT INTO customers (name, created_at) VALUES (?, ?)", "Bakyt Asanov", TODAY);
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
    }

    private static OrderItem item(long productId, String name, int quantity, String unitPrice) {
        return new OrderItem(productId, name, quantity, new BigDecimal(unitPrice));
    }

    private OrderItem laptops(int quantity) {
        return item(laptop, "Laptop", quantity, "1199.99");
    }

    private OrderItem mice(int quantity) {
        return item(mouse, "Mouse", quantity, "25.50");
    }

    /** Runs an INSERT with these values for its ? placeholders. @return the new row's id */
    private long insert(String sql, Object... values) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, values);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }

    /** Sends SQL the way any other program could, with these values for its ? placeholders. */
    private void execute(String sql, Object... values) throws SQLException {
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, values);
            ps.executeUpdate();
        }
    }

    private static void bind(PreparedStatement ps, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            ps.setObject(i + 1, values[i]);
        }
    }

    private int stock(long productId) throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT quantity FROM products WHERE id = ?")) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    /** Every row of orders, order_items and products exactly as stored, to show that a refused change changed nothing. */
    private List<String> allRows() throws SQLException {
        List<String> rows = new ArrayList<>();
        for (String sql : List.of("SELECT * FROM orders ORDER BY id", "SELECT * FROM order_items ORDER BY id",
                "SELECT * FROM products ORDER BY id")) {
            try (Connection c = database.getConnection();
                 PreparedStatement ps = c.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                int columns = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    StringBuilder row = new StringBuilder(sql).append(" -> ");
                    for (int column = 1; column <= columns; column++) {
                        row.append(rs.getString(column)).append('|');
                    }
                    rows.add(row.toString());
                }
            }
        }
        return rows;
    }

    private int count(String table) throws SQLException {
        String sql = switch (table) {
            case "orders" -> "SELECT COUNT(*) FROM orders";
            case "order_items" -> "SELECT COUNT(*) FROM order_items";
            default -> throw new IllegalArgumentException(table);
        };
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private static List<Long> ids(List<Order> orders) {
        return orders.stream().map(Order::id).toList();
    }

    @Test
    void createSavesTheOrderAndItsLinesWithTheirPricesAndTakesTheStock() throws Exception {
        long id = dao.create(aigul, List.of(laptops(2), mice(3)), TODAY);

        // 2 × 1199.99 + 3 × 25.50 = 2399.98 + 76.50
        assertEquals(new Order(id, aigul, "Айгуль Бекова", TODAY, new BigDecimal("2476.48"), OrderStatus.COMPLETED, 5),
                dao.findById(id).orElseThrow());
        assertEquals(List.of(laptops(2), mice(3)), dao.findItems(id), "the lines with the prices of the order");
        assertEquals(3, stock(laptop));
        assertEquals(7, stock(mouse));
        assertEquals(0, stock(cable), "a product that is not in the order keeps its stock");
        assertEquals(1, count("orders"));
        assertEquals(2, count("order_items"));
    }

    @Test
    void searchJoinsTheCustomerCountsUnitsAndFiltersByNameNumberAndStatus() throws Exception {
        long first = dao.create(aigul, List.of(laptops(1)), "2026-12-20");
        long second = dao.create(bakyt, List.of(mice(2), laptops(1)), "2026-12-24");
        long third = dao.create(aigul, List.of(mice(1)), "2026-12-24");
        dao.cancel(first);

        List<Order> all = dao.search("", null, null);
        assertEquals(List.of(third, second, first), ids(all), "newest first; the same day by number");
        assertEquals(List.of(1, 3, 1), all.stream().map(Order::itemCount).toList(), "units, not lines");
        assertEquals("Bakyt Asanov", all.get(1).customerName());
        assertEquals(new BigDecimal("1250.99"), all.get(1).total());

        assertEquals(List.of(third, first), ids(dao.search("АЙГУЛЬ", null, null)), "any case, any alphabet");
        assertEquals(List.of(second), ids(dao.search(String.valueOf(second), second, null)), "by number");
        assertEquals(List.of(first), ids(dao.search("", null, OrderStatus.CANCELLED)));
        assertEquals(List.of(third, second), ids(dao.search("", null, OrderStatus.COMPLETED)));
        assertEquals(List.of(), ids(dao.search("", null, OrderStatus.PENDING)));
        assertEquals(List.of(third), ids(dao.search("айгуль", null, OrderStatus.COMPLETED)));
        assertEquals(List.of(), ids(dao.search("%", null, null)), "% is a character, not a LIKE wildcard");
        assertTrue(dao.findById(999).isEmpty());
    }

    @Test
    void anOrderWithoutLinesStillAppearsWithZeroItems() throws Exception {
        // Possible in a database edited outside the app; the LEFT JOIN keeps it in the list.
        long id = insert("INSERT INTO orders (customer_id, order_date, total) VALUES (?, ?, ?)", bakyt, TODAY, 100.0);
        Order order = dao.findById(id).orElseThrow();
        assertEquals(0, order.itemCount());
        assertEquals(OrderStatus.COMPLETED, order.status(), "the column's default");
        assertEquals(List.of(id), ids(dao.search("bakyt", null, null)));
    }

    @Test
    void theLinesKeepTheirStoredPriceWhenTheProductChanges() throws Exception {
        long id = dao.create(aigul, List.of(laptops(2)), TODAY);
        execute("UPDATE products SET price = ?, name = ? WHERE id = ?", 999.0, "Laptop Pro", laptop);

        assertEquals(List.of(item(laptop, "Laptop Pro", 2, "1199.99")), dao.findItems(id),
                "the price of the order; the product's current name");
        assertEquals(new BigDecimal("2399.98"), dao.findById(id).orElseThrow().total());
    }

    @Test
    void notEnoughStockSavesNothing() throws Exception {
        List<String> before = allRows();
        OrderDao.InsufficientStockException e = assertThrows(OrderDao.InsufficientStockException.class,
                () -> dao.create(aigul, List.of(mice(1), laptops(6)), TODAY));
        assertEquals(laptop, e.item().productId());
        assertEquals(5, e.available());

        assertThrows(OrderDao.InsufficientStockException.class,
                () -> dao.create(aigul, List.of(item(cable, "Cable", 1, "9.99")), TODAY));
        assertEquals(before, allRows(), "no order, no line, and the mouse kept its stock too");
    }

    @Test
    void twoLinesOfOneProductCannotTogetherTakeMoreThanItsStock() throws Exception {
        // OrderService refuses such an order; the stock condition of the UPDATE still protects the DAO on its own:
        // each line alone passes the check (3 <= 5), but the second one finds only what the first one left.
        List<String> before = allRows();
        OrderDao.InsufficientStockException e = assertThrows(OrderDao.InsufficientStockException.class,
                () -> dao.create(aigul, List.of(laptops(3), laptops(3)), TODAY));
        assertEquals(2, e.available());
        assertEquals(before, allRows(), "the first line's stock change was rolled back");
    }

    @Test
    void theStockUpdateItselfRefusesStockThatIsGoneAfterEveryEarlierCheck() throws Exception {
        // The service's check (when the line was added) and this DAO's check before writing both see 5 laptops.
        // A test trigger then takes the stock down to 1 as soon as the line is written, so the condition of the
        // stock UPDATE (quantity >= ?) is the only check left to refuse the 3 laptops.
        execute("CREATE TRIGGER test_stock_gone AFTER INSERT ON order_items "
                + "BEGIN UPDATE products SET quantity = 1 WHERE id = NEW.product_id; END");
        List<String> before = allRows();
        OrderDao.InsufficientStockException e = assertThrows(OrderDao.InsufficientStockException.class,
                () -> dao.create(aigul, List.of(laptops(3)), TODAY));
        assertEquals(laptop, e.item().productId());
        assertEquals(1, e.available(), "the stock the UPDATE found");
        assertEquals(before, allRows(), "the order, its line and the trigger's change were all rolled back");
        assertEquals(5, stock(laptop));
    }

    @Test
    void aMissingCustomerOrProductSavesNothing() throws Exception {
        List<String> before = allRows();
        assertThrows(OrderDao.CustomerNotFoundException.class, () -> dao.create(999, List.of(laptops(1)), TODAY));
        OrderDao.ProductNotFoundException e = assertThrows(OrderDao.ProductNotFoundException.class,
                () -> dao.create(aigul, List.of(laptops(1), item(999, "Ghost", 1, "1.00")), TODAY));
        assertEquals(999, e.item().productId());
        assertEquals(before, allRows());
    }

    @Test
    void aPriceThatChangedSinceTheLineWasMadeSavesNothing() throws Exception {
        execute("UPDATE products SET price = ? WHERE id = ?", 1099.0, laptop);
        List<String> before = allRows();
        OrderDao.PriceChangedException e = assertThrows(OrderDao.PriceChangedException.class,
                () -> dao.create(aigul, List.of(mice(1), laptops(1)), TODAY));
        assertEquals(new BigDecimal("1199.99"), e.item().unitPrice());
        assertEquals(new BigDecimal("1099.00"), e.currentPrice());
        assertEquals(before, allRows());
    }

    @Test
    void aFailureHalfwayThroughRollsBackTheWholeOrder() throws Exception {
        // Fails the mouse's stock change: by then the order, both lines and the laptop's stock change are written.
        execute("CREATE TRIGGER test_fail BEFORE UPDATE OF quantity ON products WHEN OLD.name = 'Mouse' "
                + "BEGIN SELECT RAISE(ABORT, 'test failure'); END");
        List<String> before = allRows();

        DataAccessException e = assertThrows(DataAccessException.class,
                () -> dao.create(aigul, List.of(laptops(2), mice(1)), TODAY));
        assertEquals("Cannot create order", e.getMessage());
        assertEquals(before, allRows(), "no order, no line, and the laptop's stock is back at 5");
        assertEquals(5, stock(laptop));
    }

    @Test
    void cancellingReturnsTheStockOnceAndKeepsTheLines() throws Exception {
        long id = dao.create(aigul, List.of(laptops(2), mice(3)), TODAY);
        dao.cancel(id);
        assertEquals(OrderStatus.CANCELLED, dao.findById(id).orElseThrow().status());
        assertEquals(5, stock(laptop));
        assertEquals(10, stock(mouse));
        assertEquals(List.of(laptops(2), mice(3)), dao.findItems(id), "a cancelled order keeps its history");
        assertEquals(new BigDecimal("2476.48"), dao.findById(id).orElseThrow().total());

        List<String> before = allRows();
        assertThrows(OrderDao.AlreadyCancelledException.class, () -> dao.cancel(id));
        assertThrows(OrderDao.OrderNotFoundException.class, () -> dao.cancel(999));
        assertEquals(before, allRows(), "the second cancellation returned nothing");
    }

    @Test
    void aFailedCancellationChangesNothing() throws Exception {
        long id = dao.create(aigul, List.of(laptops(2), mice(3)), TODAY);
        execute("CREATE TRIGGER test_fail BEFORE UPDATE OF quantity ON products WHEN OLD.name = 'Mouse' "
                + "BEGIN SELECT RAISE(ABORT, 'test failure'); END");
        List<String> before = allRows();

        assertThrows(DataAccessException.class, () -> dao.cancel(id));
        assertEquals(before, allRows(), "still COMPLETED, and the laptop's stock was not returned on its own");
        assertEquals(3, stock(laptop));

        execute("DROP TRIGGER test_fail");
        dao.cancel(id);
        assertEquals(5, stock(laptop));
        assertEquals(10, stock(mouse));
    }

    @Test
    void cancellingAnOrderWhoseProductWasDeletedOutsideTheAppChangesNothing() throws Exception {
        long id = dao.create(aigul, List.of(laptops(1), mice(1)), TODAY);
        // Another SQLite tool with foreign keys switched off (SQLite's default) can delete a product of an order.
        try (Connection c = database.getConnection()) {
            try (PreparedStatement off = c.prepareStatement("PRAGMA foreign_keys = OFF")) {
                off.execute();
            }
            try (PreparedStatement delete = c.prepareStatement("DELETE FROM products WHERE id = ?")) {
                delete.setLong(1, mouse);
                delete.executeUpdate();
            }
        }
        List<String> before = allRows();
        OrderDao.ProductNotFoundException e = assertThrows(OrderDao.ProductNotFoundException.class, () -> dao.cancel(id));
        assertEquals(mouse, e.item().productId());
        assertEquals(before, allRows(), "the laptop's stock is not returned without the rest");
    }

    @Test
    void foreignKeysRefuseRowsThatPointNowhereAndProtectWhatOrdersUse() throws Exception {
        long id = dao.create(aigul, List.of(laptops(1)), TODAY);
        List<String> before = allRows();
        String newOrder = "INSERT INTO orders (customer_id, order_date, total) VALUES (?, ?, ?)";
        String newLine = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
        assertThrows(SQLException.class, () -> execute(newOrder, 999, TODAY, 1.0), "unknown customer");
        assertThrows(SQLException.class, () -> execute(newLine, id, 999, 1, 1.0), "unknown product");
        assertThrows(SQLException.class, () -> execute(newLine, 999, laptop, 1, 1.0), "unknown order");
        assertThrows(SQLException.class, () -> execute("DELETE FROM customers WHERE id = ?", aigul),
                "a customer with orders");
        assertThrows(SQLException.class, () -> execute("DELETE FROM products WHERE id = ?", laptop),
                "a product in an order");
        assertEquals(before, allRows());

        execute("DELETE FROM customers WHERE id = ?", bakyt);
        assertEquals(List.of(), ids(dao.search("bakyt", null, null)), "a customer without orders can go");
    }

    @Test
    void sqliteItselfRefusesNegativeStockAndInvalidLines() throws Exception {
        long id = dao.create(aigul, List.of(laptops(1)), TODAY);
        List<String> before = allRows();
        assertThrows(SQLException.class, () -> execute("UPDATE products SET quantity = quantity - ? WHERE id = ?",
                5, laptop), "4 - 5 would be negative: CHECK (quantity >= 0)");
        String newLine = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
        assertThrows(SQLException.class, () -> execute(newLine, id, mouse, 0, 25.5), "CHECK (quantity > 0)");
        assertThrows(SQLException.class, () -> execute(newLine, id, mouse, 1, -1.0), "CHECK (unit_price >= 0)");
        assertThrows(SQLException.class, () -> execute("UPDATE orders SET status = ? WHERE id = ?", "SHIPPED", id),
                "only the three statuses");
        assertEquals(before, allRows());
        assertEquals(4, stock(laptop));
    }

    @Test
    void cancellationsAtTheSameMomentReturnTheStockOnce() throws Exception {
        long id = dao.create(aigul, List.of(laptops(2), mice(3)), TODAY);
        CyclicBarrier start = new CyclicBarrier(THREADS);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                // Each thread is like another window of the app: its own DAO and its own connections.
                OrderDao own = new OrderDao(new Database(database.file()));
                start.await(10, TimeUnit.SECONDS);
                try {
                    own.cancel(id);
                    return "cancelled";
                } catch (OrderDao.AlreadyCancelledException e) {
                    return "already cancelled";
                } catch (RuntimeException e) {
                    return "error: " + e;
                }
            }));
        }
        List<String> outcomes = new ArrayList<>();
        for (Future<String> future : futures) {
            outcomes.add(future.get(30, TimeUnit.SECONDS));
        }
        assertEquals(1, outcomes.stream().filter("cancelled"::equals).count(), outcomes.toString());
        assertEquals(THREADS - 1, outcomes.stream().filter("already cancelled"::equals).count(), outcomes.toString());
        assertEquals(5, stock(laptop), "returned once, not " + THREADS + " times");
        assertEquals(10, stock(mouse));
    }
}
