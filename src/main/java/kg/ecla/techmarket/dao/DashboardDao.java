package kg.ecla.techmarket.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.MonthlySales;
import kg.ecla.techmarket.model.RecentOrder;
import kg.ecla.techmarket.util.Messages;

/** Read-only aggregate queries for the dashboard. Cancelled orders never count as sales. */
public class DashboardDao {

    /** For {@link #lowStock}: SQLite reads a negative LIMIT as "no limit". */
    static final int NO_LIMIT = -1;

    private final Database database;

    public DashboardDao(Database database) {
        this.database = database;
    }

    public int countRows(String table) {
        // Table name comes from a fixed whitelist, never from user input.
        String sql = switch (table) {
            case "products" -> "SELECT COUNT(*) FROM products";
            case "customers" -> "SELECT COUNT(*) FROM customers";
            case "orders" -> "SELECT COUNT(*) FROM orders";
            default -> throw new IllegalArgumentException("Unsupported table: " + table);
        };
        return queryNumber(sql).intValue();
    }

    public double totalRevenue() {
        return queryNumber("SELECT COALESCE(SUM(total), 0) FROM orders WHERE status <> 'CANCELLED'").doubleValue();
    }

    public int countLowStock() {
        return queryNumber("SELECT COUNT(*) FROM products WHERE quantity <= low_stock_threshold").intValue();
    }

    public List<LowStockItem> findLowStock(int limit) {
        try (Connection c = database.getConnection()) {
            return lowStock(c, limit);
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.dashboard.lowStock"), e);
        }
    }

    /** The products at or below their minimum stock, the smallest quantity first; also used by {@link ReportDao}. */
    static List<LowStockItem> lowStock(Connection c, int limit) throws SQLException {
        String sql = "SELECT p.id, p.name, c.name AS category, p.quantity, p.low_stock_threshold "
                + "FROM products p JOIN categories c ON c.id = p.category_id "
                + "WHERE p.quantity <= p.low_stock_threshold ORDER BY p.quantity, p.name LIMIT ?";
        List<LowStockItem> items = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new LowStockItem(rs.getLong(1), rs.getString(2), rs.getString(3),
                            rs.getInt(4), rs.getInt(5)));
                }
            }
        }
        return items;
    }

    public List<RecentOrder> findRecentOrders(int limit) {
        String sql = "SELECT o.id, cu.name, o.order_date, o.total, o.status "
                + "FROM orders o JOIN customers cu ON cu.id = o.customer_id "
                + "ORDER BY o.order_date DESC, o.id DESC LIMIT ?";
        List<RecentOrder> orders = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(new RecentOrder(rs.getLong(1), rs.getString(2), rs.getString(3),
                            rs.getDouble(4), rs.getString(5)));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.dashboard.recentOrders"), e);
        }
        return orders;
    }

    /** Last {@code months} months that have sales, oldest first (dates are stored as YYYY-MM-DD). */
    public List<MonthlySales> findMonthlySales(int months) {
        String sql = "SELECT substr(order_date, 1, 7) AS month, SUM(total) FROM orders "
                + "WHERE status <> 'CANCELLED' GROUP BY month ORDER BY month DESC LIMIT ?";
        List<MonthlySales> sales = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, months);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sales.add(new MonthlySales(rs.getString(1), rs.getDouble(2)));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.dashboard.monthlySales"), e);
        }
        Collections.reverse(sales);
        return sales;
    }

    private Number queryNumber(String sql) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException(Messages.get("db.dashboard.totals"), e);
        }
    }
}
