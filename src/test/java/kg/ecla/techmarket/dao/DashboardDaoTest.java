package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.MonthlySales;
import kg.ecla.techmarket.model.RecentOrder;

class DashboardDaoTest {

    @TempDir Path tempDir;
    private Database database;
    private DashboardDao dao;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        dao = new DashboardDao(database);
        try (Connection c = database.getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO categories(name) VALUES ('Laptops'), ('Phones')");
            st.execute("INSERT INTO products(name, category_id, price, quantity, low_stock_threshold, created_at) VALUES "
                    + "('ThinkPad', 1, 1200, 2, 5, '2026-01-01'), ('Pixel', 2, 700, 50, 5, '2026-01-01')");
            st.execute("INSERT INTO customers(name, created_at) VALUES ('Aida', '2026-01-01')");
            st.execute("INSERT INTO orders(customer_id, order_date, total, status) VALUES "
                    + "(1, '2026-04-10', 100, 'COMPLETED'), (1, '2026-05-02', 250, 'COMPLETED'), "
                    + "(1, '2026-05-20', 999, 'CANCELLED')");
        }
    }

    @Test
    void countsAndRevenueExcludeCancelled() {
        assertEquals(2, dao.countRows("products"));
        assertEquals(1, dao.countRows("customers"));
        assertEquals(3, dao.countRows("orders"));
        assertEquals(350.0, dao.totalRevenue(), 0.001);
    }

    @Test
    void lowStockJoinsCategoryName() {
        assertEquals(1, dao.countLowStock());
        List<LowStockItem> items = dao.findLowStock(10);
        assertEquals("ThinkPad", items.get(0).productName());
        assertEquals("Laptops", items.get(0).categoryName());
    }

    @Test
    void recentOrdersJoinCustomerNewestFirst() {
        List<RecentOrder> orders = dao.findRecentOrders(2);
        assertEquals(2, orders.size());
        assertEquals("2026-05-20", orders.get(0).orderDate());
        assertEquals("Aida", orders.get(0).customerName());
    }

    @Test
    void monthlySalesOldestFirst() {
        List<MonthlySales> sales = dao.findMonthlySales(6);
        assertEquals(List.of(new MonthlySales("2026-04", 100.0), new MonthlySales("2026-05", 250.0)), sales);
    }

    @Test
    void foreignKeysAreEnforced() throws SQLException {
        try (Connection c = database.getConnection(); Statement st = c.createStatement()) {
            assertThrows(SQLException.class, () -> st.execute("DELETE FROM categories WHERE id = 1"));
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO orders(customer_id, order_date, total) VALUES (99, '2026-01-01', 1)"));
        }
    }

    @Test
    void rejectsUnknownTableName() {
        assertThrows(IllegalArgumentException.class, () -> dao.countRows("users; DROP TABLE users"));
    }
}
