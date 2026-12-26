package kg.ecla.techmarket.dao;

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
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.util.Messages;

/** SQL access for the categories table, including how many products each category holds. */
public class CategoryDao {

    private final Database database;

    public CategoryDao(Database database) {
        this.database = database;
    }

    /** All categories sorted by name, case-insensitively in any alphabet. */
    public List<Category> findAll() {
        String sql = "SELECT id, name, description FROM categories ORDER BY unicode_lower(name), id";
        List<Category> categories = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                categories.add(map(rs));
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.categories.load"), e);
        }
        return categories;
    }

    /**
     * Categories whose name contains {@code nameQuery} (case-insensitive in any alphabet; blank means all),
     * each with its number of products, sorted by name. The LEFT JOIN keeps empty categories with a count of 0.
     */
    public List<CategorySummary> search(String nameQuery) {
        String sql = "SELECT c.id, c.name, c.description, COUNT(p.id) AS product_count "
                + "FROM categories c LEFT JOIN products p ON p.category_id = c.id "
                + "WHERE unicode_lower(c.name) LIKE ? ESCAPE '\\' "
                + "GROUP BY c.id, c.name, c.description "
                + "ORDER BY unicode_lower(c.name), c.id";
        List<CategorySummary> summaries = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, LikePatterns.contains(nameQuery));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    summaries.add(new CategorySummary(map(rs), rs.getInt("product_count")));
                }
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.categories.search"), e);
        }
        return summaries;
    }

    public Optional<Category> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT id, name, description FROM categories WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.load"), e);
        }
    }

    /** Number of products that belong to the category. */
    public int countProducts(long categoryId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM products WHERE category_id = ?")) {
            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.countProducts"), e);
        }
    }

    /** True if a category other than {@code excludeId} already has this name (case-insensitive). */
    public boolean existsByName(String name, long excludeId) {
        String sql = "SELECT EXISTS(SELECT 1 FROM categories WHERE unicode_lower(name) = unicode_lower(?) AND id <> ?)";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.checkName"), e);
        }
    }

    /** @return the generated id */
    public long insert(Category category) {
        String sql = "INSERT INTO categories (name, description) VALUES (?, ?)";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category.name());
            ps.setString(2, category.description());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.create"), e);
        }
    }

    /** Updates the name and description. @return false if the category no longer exists */
    public boolean update(Category category) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE categories SET name = ?, description = ? WHERE id = ?")) {
            ps.setString(1, category.name());
            ps.setString(2, category.description());
            ps.setLong(3, category.id());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.update"), e);
        }
    }

    /**
     * @return false if the category did not exist. A category that still has products is protected by the
     *         foreign key (ON DELETE RESTRICT) and raises a FOREIGN_KEY {@code ConstraintViolationException}.
     */
    public boolean delete(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM categories WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.category.delete"), e);
        }
    }

    private static Category map(ResultSet rs) throws SQLException {
        return new Category(rs.getLong("id"), rs.getString("name"), rs.getString("description"));
    }
}
