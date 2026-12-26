package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.OrderItem;

/**
 * Builds sales in a temporary test database for the report tests. Orders are created and cancelled through
 * the real {@link OrderDao}, so they are stored exactly as the app stores them, with the stock lowered and the
 * total computed by the order transaction. Only a PENDING order, which the app never creates, is inserted by hand.
 */
public final class SalesData {

    /** A product of the test database; {@link #times} makes an order line at its current price. */
    public record Item(long id, String name, BigDecimal price) {
        public OrderItem times(int quantity) {
            return new OrderItem(id, name, quantity, price);
        }
    }

    private final Database database;
    private final OrderDao orders;
    private final long category;

    public SalesData(Database database) throws SQLException {
        this.database = database;
        this.orders = new OrderDao(database);
        this.category = insert("INSERT INTO categories (name) VALUES (?)", "Electronics");
    }

    /** Another category than the "Electronics" of {@link #product(String, String)}. @return its id */
    public long category(String name) throws SQLException {
        return insert("INSERT INTO categories (name) VALUES (?)", name);
    }

    /** A product with plenty of stock, so no test order is refused for stock. */
    public Item product(String name, String price) throws SQLException {
        return product(name, price, category, 10_000, 5);
    }

    public Item product(String name, String price, long categoryId, int quantity, int minimumStock)
            throws SQLException {
        long id = insert("INSERT INTO products (name, category_id, price, quantity, low_stock_threshold, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
                name, categoryId, Double.parseDouble(price), quantity, minimumStock, "2026-01-01");
        return new Item(id, name, new BigDecimal(price));
    }

    /**
     * A customer. The encrypted phone and address columns get placeholder text that is not real ciphertext;
     * a report must never read them, so no key is needed.
     */
    public long customer(String name) throws SQLException {
        return insert("INSERT INTO customers (name, email, phone_enc, address_enc, created_at) VALUES (?, ?, ?, ?, ?)",
                name, null, "ENCRYPTED-PHONE-" + name, "ENCRYPTED-ADDRESS-" + name, "2026-01-01");
    }

    /** A completed order on this day (YYYY-MM-DD), saved by the real order transaction. @return its id */
    public long order(String date, long customer, OrderItem... lines) {
        return orders.create(customer, List.of(lines), date);
    }

    /** A completed order on this day that is then cancelled through the real cancel transaction. */
    public long cancelledOrder(String date, long customer, OrderItem... lines) {
        long id = order(date, customer, lines);
        orders.cancel(id);
        return id;
    }

    public void cancel(long orderId) {
        orders.cancel(orderId);
    }

    /** A PENDING order with one line, inserted by hand: the schema allows the status, but the app never creates it. */
    public long pendingOrder(String date, long customer, Item item, int quantity) throws SQLException {
        BigDecimal total = item.price().multiply(BigDecimal.valueOf(quantity));
        long id = insert("INSERT INTO orders (customer_id, order_date, total, status) VALUES (?, ?, ?, ?)",
                customer, date, total.doubleValue(), "PENDING");
        insert("INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)",
                id, item.id(), quantity, item.price().doubleValue());
        return id;
    }

    /** Runs SQL the way any other program could, with these values for its ? placeholders. */
    public void execute(String sql, Object... values) throws SQLException {
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, values);
            ps.execute();
        }
    }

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

    private static void bind(PreparedStatement ps, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            ps.setObject(i + 1, values[i]);
        }
    }
}
