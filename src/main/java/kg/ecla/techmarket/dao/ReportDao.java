package kg.ecla.techmarket.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.Transactions;
import kg.ecla.techmarket.model.Inventory;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.TopCategory;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;
import kg.ecla.techmarket.util.Messages;

/**
 * Read-only sales and inventory queries for the Reports page.
 * <p>
 * Every sales query takes the same date range, {@code from <= order_date < toExclusive}. Dates are stored as
 * YYYY-MM-DD text, which sorts like the dates themselves, so a plain text comparison is enough.
 * A null bound means "no limit on that side"; because of that option SQLite scans the orders, without the date index.
 * <p>
 * Only orders with the status COMPLETED are sales; the status is bound as a parameter from {@link OrderStatus}.
 * Money is added up in whole cents ({@code CAST(ROUND(x * 100) AS INTEGER)}), so the sums are exact even though
 * SQLite stores the amounts as REAL.
 * <p>
 * The inventory figures describe the stock as it is now, so they take no date range.
 */
public class ReportDao {

    /** The range condition every sales query ends with; bound by {@link #bindRange}. */
    private static final String IN_RANGE =
            "(? IS NULL OR o.order_date >= ?) AND (? IS NULL OR o.order_date < ?)";

    private static final String CENTS_OF_TOTAL = "CAST(ROUND(o.total * 100) AS INTEGER)";

    private static final String COUNTS_SQL =
            "SELECT COUNT(*), "
            + "COALESCE(SUM(CASE WHEN o.status = ? THEN 1 ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN o.status = ? THEN 1 ELSE 0 END), 0), "
            + "COALESCE(SUM(CASE WHEN o.status = ? THEN " + CENTS_OF_TOTAL + " ELSE 0 END), 0) "
            + "FROM orders o WHERE " + IN_RANGE;

    private static final String UNITS_SQL =
            "SELECT COALESCE(SUM(oi.quantity), 0) FROM order_items oi JOIN orders o ON o.id = oi.order_id "
            + "WHERE o.status = ? AND " + IN_RANGE;

    /** The first 10 characters of a date are the day, the first 7 the month. */
    private static final String TIMELINE_SQL =
            "SELECT substr(o.order_date, 1, ?) AS period, COUNT(*), SUM(" + CENTS_OF_TOTAL + ") "
            + "FROM orders o WHERE o.status = ? AND " + IN_RANGE + " GROUP BY period ORDER BY period";

    private static final String UNITS_AND_CENTS =
            "SUM(oi.quantity) AS units, SUM(CAST(ROUND(oi.quantity * oi.unit_price * 100) AS INTEGER)) AS cents ";

    private static final String TOP_PRODUCTS_SQL =
            "SELECT p.id, p.name, " + UNITS_AND_CENTS
            + "FROM order_items oi JOIN orders o ON o.id = oi.order_id JOIN products p ON p.id = oi.product_id "
            + "WHERE o.status = ? AND " + IN_RANGE + " "
            + "GROUP BY p.id, p.name ORDER BY units DESC, cents DESC, unicode_lower(p.name), p.id LIMIT ?";

    /** An order line does not store a category, so its units count for the category the product has now. */
    private static final String TOP_CATEGORIES_SQL =
            "SELECT c.id, c.name, " + UNITS_AND_CENTS
            + "FROM order_items oi JOIN orders o ON o.id = oi.order_id JOIN products p ON p.id = oi.product_id "
            + "JOIN categories c ON c.id = p.category_id "
            + "WHERE o.status = ? AND " + IN_RANGE + " "
            + "GROUP BY c.id, c.name ORDER BY units DESC, cents DESC, unicode_lower(c.name), c.id LIMIT ?";

    /** Only the customer's id and name: the encrypted phone and address columns are never selected. */
    private static final String TOP_CUSTOMERS_SQL =
            "SELECT cu.id, cu.name, COUNT(*) AS orders, SUM(" + CENTS_OF_TOTAL + ") AS cents "
            + "FROM orders o JOIN customers cu ON cu.id = o.customer_id "
            + "WHERE o.status = ? AND " + IN_RANGE + " "
            + "GROUP BY cu.id, cu.name ORDER BY cents DESC, orders DESC, unicode_lower(cu.name), cu.id LIMIT ?";

    private static final String INVENTORY_SQL =
            "SELECT COALESCE(SUM(CAST(ROUND(price * 100) AS INTEGER) * quantity), 0), COALESCE(SUM(quantity), 0) "
            + "FROM products";

    /** The order counts and sums of one range. */
    public record Totals(int totalOrders, int completedOrders, int cancelledOrders, BigDecimal revenue, int unitsSold) {
    }

    /** All figures of one range and the current inventory, read in one snapshot. */
    public record Snapshot(Totals totals, List<SalesPoint> timeline, List<TopProduct> topProducts,
                           List<TopCategory> topCategories, List<TopCustomer> topCustomers, Inventory inventory) {
    }

    private final Database database;

    public ReportDao(Database database) {
        this.database = database;
    }

    /**
     * Reads every figure of the Reports page in one read transaction, so the cards, the charts and the lists
     * describe the same moment even if an order is created or cancelled meanwhile.
     *
     * @param from        the first day included, or null
     * @param toExclusive the first day no longer included, or null
     * @param byMonth     one timeline point per month instead of per day
     * @param topLimit    how many products, categories and customers to rank
     */
    public Snapshot load(LocalDate from, LocalDate toExclusive, boolean byMonth, int topLimit) {
        String start = from == null ? null : from.toString();
        String end = toExclusive == null ? null : toExclusive.toString();
        try (Connection c = database.getConnection()) {
            return Transactions.read(c, tx -> new Snapshot(
                    totals(tx, start, end), timeline(tx, start, end, byMonth),
                    topProducts(tx, start, end, topLimit), topCategories(tx, start, end, topLimit),
                    topCustomers(tx, start, end, topLimit), inventory(tx)));
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.report.load"), e);
        }
    }

    private static Totals totals(Connection tx, String start, String end) throws SQLException {
        int total;
        int completed;
        int cancelled;
        long cents;
        try (PreparedStatement ps = tx.prepareStatement(COUNTS_SQL)) {
            ps.setString(1, OrderStatus.COMPLETED.name());
            ps.setString(2, OrderStatus.CANCELLED.name());
            ps.setString(3, OrderStatus.COMPLETED.name());
            bindRange(ps, 4, start, end);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next(); // an aggregate without GROUP BY always returns one row
                total = rs.getInt(1);
                completed = rs.getInt(2);
                cancelled = rs.getInt(3);
                cents = rs.getLong(4);
            }
        }
        int units;
        try (PreparedStatement ps = tx.prepareStatement(UNITS_SQL)) {
            ps.setString(1, OrderStatus.COMPLETED.name());
            bindRange(ps, 2, start, end);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                units = rs.getInt(1);
            }
        }
        return new Totals(total, completed, cancelled, money(cents), units);
    }

    private static List<SalesPoint> timeline(Connection tx, String start, String end, boolean byMonth)
            throws SQLException {
        List<SalesPoint> points = new ArrayList<>();
        try (PreparedStatement ps = tx.prepareStatement(TIMELINE_SQL)) {
            ps.setInt(1, byMonth ? 7 : 10);
            ps.setString(2, OrderStatus.COMPLETED.name());
            bindRange(ps, 3, start, end);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    points.add(new SalesPoint(rs.getString(1), rs.getInt(2), money(rs.getLong(3))));
                }
            }
        }
        return points;
    }

    private static List<TopProduct> topProducts(Connection tx, String start, String end, int limit)
            throws SQLException {
        List<TopProduct> products = new ArrayList<>();
        try (PreparedStatement ps = tx.prepareStatement(TOP_PRODUCTS_SQL)) {
            ps.setString(1, OrderStatus.COMPLETED.name());
            int next = bindRange(ps, 2, start, end);
            ps.setInt(next, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    products.add(new TopProduct(rs.getLong(1), rs.getString(2), rs.getInt(3), money(rs.getLong(4))));
                }
            }
        }
        return products;
    }

    private static List<TopCategory> topCategories(Connection tx, String start, String end, int limit)
            throws SQLException {
        List<TopCategory> categories = new ArrayList<>();
        try (PreparedStatement ps = tx.prepareStatement(TOP_CATEGORIES_SQL)) {
            ps.setString(1, OrderStatus.COMPLETED.name());
            int next = bindRange(ps, 2, start, end);
            ps.setInt(next, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    categories.add(new TopCategory(rs.getLong(1), rs.getString(2), rs.getInt(3), money(rs.getLong(4))));
                }
            }
        }
        return categories;
    }

    private static List<TopCustomer> topCustomers(Connection tx, String start, String end, int limit)
            throws SQLException {
        List<TopCustomer> customers = new ArrayList<>();
        try (PreparedStatement ps = tx.prepareStatement(TOP_CUSTOMERS_SQL)) {
            ps.setString(1, OrderStatus.COMPLETED.name());
            int next = bindRange(ps, 2, start, end);
            ps.setInt(next, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    customers.add(new TopCustomer(rs.getLong(1), rs.getString(2), rs.getInt(3), money(rs.getLong(4))));
                }
            }
        }
        return customers;
    }

    private static Inventory inventory(Connection tx) throws SQLException {
        try (PreparedStatement ps = tx.prepareStatement(INVENTORY_SQL); ResultSet rs = ps.executeQuery()) {
            rs.next(); // an aggregate without GROUP BY always returns one row
            return new Inventory(money(rs.getLong(1)), rs.getLong(2), DashboardDao.lowStock(tx, DashboardDao.NO_LIMIT));
        }
    }

    /** Binds the four parameters of {@link #IN_RANGE} from {@code index} on; returns the next free index. */
    private static int bindRange(PreparedStatement ps, int index, String start, String end) throws SQLException {
        bindNullableText(ps, index, start);
        bindNullableText(ps, index + 1, start);
        bindNullableText(ps, index + 2, end);
        bindNullableText(ps, index + 3, end);
        return index + 4;
    }

    private static void bindNullableText(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    private static BigDecimal money(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }
}
