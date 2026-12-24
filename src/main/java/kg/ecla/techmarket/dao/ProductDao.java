package kg.ecla.techmarket.dao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.model.Product;

/** SQL access for the products table. Every query joins categories to get the category name. */
public class ProductDao {

    private static final String SELECT_WITH_CATEGORY =
            "SELECT p.id, p.name, p.category_id, c.name AS category_name, p.price, p.quantity, "
            + "p.low_stock_threshold, p.created_at "
            + "FROM products p JOIN categories c ON c.id = p.category_id ";

    private final Database database;

    public ProductDao(Database database) {
        this.database = database;
    }

    /**
     * Products whose name contains {@code nameQuery} (case-insensitive; blank means any name),
     * optionally limited to one category ({@code categoryId == null} means all categories).
     */
    public List<Product> search(String nameQuery, Long categoryId) {
        String sql = SELECT_WITH_CATEGORY
                + "WHERE unicode_lower(p.name) LIKE ? ESCAPE '\\' AND (? IS NULL OR p.category_id = ?) "
                + "ORDER BY unicode_lower(p.name), p.id";
        List<Product> products = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, containsPattern(nameQuery));
            setNullableLong(ps, 2, categoryId);
            setNullableLong(ps, 3, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    products.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot search products", e);
        }
        return products;
    }

    public Optional<Product> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_WITH_CATEGORY + "WHERE p.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot load product", e);
        }
    }

    /** True if a product other than {@code excludeId} already has this name (case-insensitive). */
    public boolean existsByName(String name, long excludeId) {
        String sql = "SELECT EXISTS(SELECT 1 FROM products WHERE unicode_lower(name) = unicode_lower(?) AND id <> ?)";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot check product name", e);
        }
    }

    /** @return the generated id */
    public long insert(Product product) {
        String sql = "INSERT INTO products (name, category_id, price, quantity, low_stock_threshold, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindEditableColumns(ps, product);
            ps.setString(6, product.createdAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot create product", e);
        }
    }

    /** Updates everything except id and created_at. @return false if the product no longer exists */
    public boolean update(Product product) {
        String sql = "UPDATE products SET name = ?, category_id = ?, price = ?, quantity = ?, "
                + "low_stock_threshold = ? WHERE id = ?";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bindEditableColumns(ps, product);
            ps.setLong(6, product.id());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot update product", e);
        }
    }

    /**
     * @return false if the product did not exist. A product referenced by order items is protected by
     *         the foreign key and raises a FOREIGN_KEY {@code ConstraintViolationException}.
     */
    public boolean delete(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot delete product", e);
        }
    }

    /** Builds a LIKE pattern; '%', '_' and '\' typed by the user are matched literally, not as wildcards. */
    static String containsPattern(String query) {
        String text = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static void bindEditableColumns(PreparedStatement ps, Product product) throws SQLException {
        ps.setString(1, product.name());
        ps.setLong(2, product.categoryId());
        // SQLite has no DECIMAL type; prices are validated to 2 decimals and stored as REAL.
        ps.setDouble(3, product.price().doubleValue());
        ps.setInt(4, product.quantity());
        ps.setInt(5, product.lowStockThreshold());
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }

    private static Product map(ResultSet rs) throws SQLException {
        return new Product(rs.getLong("id"), rs.getString("name"), rs.getLong("category_id"),
                rs.getString("category_name"), toMoney(rs.getDouble("price")), rs.getInt("quantity"),
                rs.getInt("low_stock_threshold"), rs.getString("created_at"));
    }

    /** BigDecimal.valueOf uses the shortest decimal form of the double, so 1199.99 reads back as 1199.99. */
    private static BigDecimal toMoney(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
