package kg.ecla.techmarket.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.model.Category;

/** SQL access for the categories table. */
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
                categories.add(new Category(rs.getLong("id"), rs.getString("name"), rs.getString("description")));
            }
        } catch (SQLException e) {
            throw SqlErrors.translate("Cannot load categories", e);
        }
        return categories;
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
            throw SqlErrors.translate("Cannot check category name", e);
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
            throw SqlErrors.translate("Cannot create category", e);
        }
    }
}
