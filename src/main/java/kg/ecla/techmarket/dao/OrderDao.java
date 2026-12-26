package kg.ecla.techmarket.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.db.Transactions;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.util.Messages;

/**
 * SQL access for orders and their lines (order_items).
 * <p>
 * Creating and cancelling an order change several tables, so each runs as one transaction
 * ({@link Transactions#immediate}): the order, its lines and the stock of its products change together or not
 * at all. Inside that transaction, with SQLite's write lock held, everything that another window of the app
 * could have changed is checked again: the customer and the products still exist, the prices are still the
 * ones of the order, and there is enough stock. A second order for the same products waits for the lock and
 * then sees the reduced stock.
 * <p>
 * A line's subtotal is not stored: it is always quantity × unit_price, and both are stored with the line.
 */
public class OrderDao {

    private static final String SELECT_ORDER =
            "SELECT o.id, o.customer_id, cu.name AS customer_name, o.order_date, o.total, o.status, "
            + "COALESCE(SUM(oi.quantity), 0) AS item_count "
            + "FROM orders o "
            + "JOIN customers cu ON cu.id = o.customer_id "
            + "LEFT JOIN order_items oi ON oi.order_id = o.id ";

    private final Database database;

    public OrderDao(Database database) {
        this.database = database;
    }

    /**
     * Orders whose customer name contains {@code customerQuery} (case-insensitive in any alphabet; blank means
     * any name) or whose id is {@code orderId} (null for none), with the given status (null for any), newest first.
     */
    public List<Order> search(String customerQuery, Long orderId, OrderStatus status) {
        String sql = SELECT_ORDER
                + "WHERE (unicode_lower(cu.name) LIKE ? ESCAPE '\\' OR o.id = ?) AND (? IS NULL OR o.status = ?) "
                + "GROUP BY o.id ORDER BY o.order_date DESC, o.id DESC";
        String statusName = status == null ? null : status.name();
        List<Order> orders = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, LikePatterns.contains(customerQuery));
            SqlValues.setNullableLong(ps, 2, orderId);
            ps.setString(3, statusName);
            ps.setString(4, statusName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.orders.search"), e);
        }
        return orders;
    }

    public Optional<Order> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_ORDER + "WHERE o.id = ? GROUP BY o.id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.order.load"), e);
        }
    }

    /** The lines of the order in the order they were added, with the product names and the stored unit prices. */
    public List<OrderItem> findItems(long orderId) {
        String sql = "SELECT oi.product_id, p.name, oi.quantity, oi.unit_price "
                + "FROM order_items oi JOIN products p ON p.id = oi.product_id "
                + "WHERE oi.order_id = ? ORDER BY oi.id";
        List<OrderItem> items = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new OrderItem(rs.getLong("product_id"), rs.getString("name"), rs.getInt("quantity"),
                            SqlValues.toMoney(rs.getDouble("unit_price"))));
                }
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.order.items"), e);
        }
        return items;
    }

    /**
     * Saves a new COMPLETED order with its lines and takes the ordered quantities out of stock, in one transaction.
     *
     * @param items one line per product; each unit price must be the product's current price
     * @return the id of the new order
     * @throws CustomerNotFoundException  if the customer does not exist
     * @throws ProductNotFoundException   if a product does not exist
     * @throws PriceChangedException      if a product's price is no longer the line's unit price
     * @throws InsufficientStockException if a product has less stock than the line's quantity
     *                                    (in every case nothing is saved and no stock changes)
     */
    public long create(long customerId, List<OrderItem> items, String orderDate) {
        try (Connection c = database.getConnection()) {
            return Transactions.immediate(c, tx -> {
                if (!exists(tx, "SELECT EXISTS(SELECT 1 FROM customers WHERE id = ?)", customerId)) {
                    throw new CustomerNotFoundException();
                }
                for (OrderItem item : items) {
                    checkProduct(tx, item);
                }
                long orderId = insertOrder(tx, customerId, orderDate, OrderItem.totalOf(items));
                for (OrderItem item : items) {
                    insertItem(tx, orderId, item);
                    takeFromStock(tx, item);
                }
                return orderId;
            });
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.order.create"), e);
        }
    }

    /**
     * Marks the order CANCELLED and adds the quantities of its lines back to the stock, in one transaction.
     * Only an order that is not cancelled yet is changed, so its stock can never be returned twice.
     *
     * @throws AlreadyCancelledException if the order was cancelled before
     * @throws OrderNotFoundException    if there is no such order
     * @throws ProductNotFoundException  if a product of the order no longer exists (possible only if it was
     *                                   deleted outside the app with foreign keys switched off)
     *                                   (in every case nothing changes)
     */
    public void cancel(long orderId) {
        try (Connection c = database.getConnection()) {
            Transactions.immediate(c, tx -> {
                if (!markCancelled(tx, orderId)) {
                    if (exists(tx, "SELECT EXISTS(SELECT 1 FROM orders WHERE id = ?)", orderId)) {
                        throw new AlreadyCancelledException();
                    }
                    throw new OrderNotFoundException();
                }
                returnToStock(tx, orderId);
                return null;
            });
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.order.cancel"), e);
        }
    }

    /** {@code sql} is one of the fixed EXISTS queries of this class, with one id parameter. */
    private static boolean exists(Connection c, String sql, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    /** The product exists, still has the line's price, and has enough stock for the line. */
    private static void checkProduct(Connection tx, OrderItem item) throws SQLException {
        try (PreparedStatement ps = tx.prepareStatement("SELECT price, quantity FROM products WHERE id = ?")) {
            ps.setLong(1, item.productId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new ProductNotFoundException(item);
                }
                BigDecimal price = SqlValues.toMoney(rs.getDouble("price"));
                if (price.compareTo(item.unitPrice()) != 0) {
                    throw new PriceChangedException(item, price);
                }
                int stock = rs.getInt("quantity");
                if (stock < item.quantity()) {
                    throw new InsufficientStockException(item, stock);
                }
            }
        }
    }

    private static long insertOrder(Connection tx, long customerId, String orderDate, BigDecimal total)
            throws SQLException {
        String sql = "INSERT INTO orders (customer_id, order_date, total, status) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = tx.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, customerId);
            ps.setString(2, orderDate);
            ps.setDouble(3, total.doubleValue());
            ps.setString(4, OrderStatus.COMPLETED.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No id was generated for the new order");
                }
                return keys.getLong(1);
            }
        }
    }

    /** The unit price is stored with the line, so later price changes never change this order. */
    private static void insertItem(Connection tx, long orderId, OrderItem item) throws SQLException {
        String sql = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = tx.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            ps.setLong(2, item.productId());
            ps.setInt(3, item.quantity());
            ps.setDouble(4, item.unitPrice().doubleValue());
            ps.executeUpdate();
        }
    }

    /**
     * The condition {@code quantity >= ?} means the stock can never go below zero, even without the check
     * before it; the table's CHECK (quantity >= 0) would refuse that as well.
     */
    private static void takeFromStock(Connection tx, OrderItem item) throws SQLException {
        String sql = "UPDATE products SET quantity = quantity - ? WHERE id = ? AND quantity >= ?";
        try (PreparedStatement ps = tx.prepareStatement(sql)) {
            ps.setInt(1, item.quantity());
            ps.setLong(2, item.productId());
            ps.setInt(3, item.quantity());
            if (ps.executeUpdate() != 1) {
                throw new InsufficientStockException(item, stockOf(tx, item.productId()));
            }
        }
    }

    private static int stockOf(Connection tx, long productId) throws SQLException {
        try (PreparedStatement ps = tx.prepareStatement("SELECT quantity FROM products WHERE id = ?")) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Changes only an order that is not cancelled yet. @return false if no row changed */
    private static boolean markCancelled(Connection tx, long orderId) throws SQLException {
        try (PreparedStatement ps = tx.prepareStatement("UPDATE orders SET status = ? WHERE id = ? AND status <> ?")) {
            ps.setString(1, OrderStatus.CANCELLED.name());
            ps.setLong(2, orderId);
            ps.setString(3, OrderStatus.CANCELLED.name());
            return ps.executeUpdate() == 1;
        }
    }

    /** Adds the quantity of every line of the order back to its product. */
    private static void returnToStock(Connection tx, long orderId) throws SQLException {
        List<OrderItem> lines = new ArrayList<>();
        try (PreparedStatement ps = tx.prepareStatement(
                "SELECT product_id, quantity, unit_price FROM order_items WHERE order_id = ? ORDER BY id")) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lines.add(new OrderItem(rs.getLong("product_id"), null, rs.getInt("quantity"),
                            SqlValues.toMoney(rs.getDouble("unit_price"))));
                }
            }
        }
        try (PreparedStatement ps = tx.prepareStatement("UPDATE products SET quantity = quantity + ? WHERE id = ?")) {
            for (OrderItem line : lines) {
                ps.setInt(1, line.quantity());
                ps.setLong(2, line.productId());
                if (ps.executeUpdate() != 1) {
                    throw new ProductNotFoundException(line);
                }
            }
        }
    }

    private static Order map(ResultSet rs) throws SQLException {
        return new Order(rs.getLong("id"), rs.getLong("customer_id"), rs.getString("customer_name"),
                rs.getString("order_date"), SqlValues.toMoney(rs.getDouble("total")),
                OrderStatus.valueOf(rs.getString("status")), rs.getInt("item_count"));
    }

    /** The customer of a new order does not exist. */
    public static class CustomerNotFoundException extends RuntimeException {
        public CustomerNotFoundException() {
            super("The customer does not exist");
        }
    }

    /** A product of the order does not exist. */
    public static class ProductNotFoundException extends RuntimeException {
        private final OrderItem item;

        public ProductNotFoundException(OrderItem item) {
            super("A product of the order does not exist");
            this.item = item;
        }

        public OrderItem item() {
            return item;
        }
    }

    /** A product's current price is not the unit price of the line, for example because it was edited meanwhile. */
    public static class PriceChangedException extends RuntimeException {
        private final OrderItem item;
        private final BigDecimal currentPrice;

        public PriceChangedException(OrderItem item, BigDecimal currentPrice) {
            super("The price of a product has changed");
            this.item = item;
            this.currentPrice = currentPrice;
        }

        public OrderItem item() {
            return item;
        }

        public BigDecimal currentPrice() {
            return currentPrice;
        }
    }

    /** A product has less stock than the line's quantity. */
    public static class InsufficientStockException extends RuntimeException {
        private final OrderItem item;
        private final int available;

        public InsufficientStockException(OrderItem item, int available) {
            super("Not enough stock");
            this.item = item;
            this.available = available;
        }

        public OrderItem item() {
            return item;
        }

        public int available() {
            return available;
        }
    }

    /** There is no order with this id. */
    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException() {
            super("The order does not exist");
        }
    }

    /** The order was already cancelled, so its stock was already returned. */
    public static class AlreadyCancelledException extends RuntimeException {
        public AlreadyCancelledException() {
            super("The order is already cancelled");
        }
    }
}
