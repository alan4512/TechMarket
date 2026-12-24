package kg.ecla.techmarket.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Base64;
import java.util.Optional;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.model.User;

/** SQL access for the users table. */
public class UserDao {

    private final Database database;

    public UserDao(Database database) {
        this.database = database;
    }

    public boolean anyUserExists() {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT EXISTS(SELECT 1 FROM users)");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot check users", e);
        }
    }

    public boolean usernameExists(String username) {
        return findByUsername(username).isPresent();
    }

    public Optional<User> findByUsername(String username) {
        String sql = "SELECT id, username, password_hash, password_salt, iterations, key_salt, created_at "
                + "FROM users WHERE username = ?";
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot load user", e);
        }
    }

    /** @return the generated id; {@link SQLException} with UNIQUE violation is reported as {@link DuplicateUsernameException} */
    public long insert(User user) {
        String sql = "INSERT INTO users (username, password_hash, password_salt, iterations, key_salt, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.username());
            ps.setString(2, encode(user.passwordHash()));
            ps.setString(3, encode(user.passwordSalt()));
            ps.setInt(4, user.iterations());
            ps.setString(5, encode(user.keySalt()));
            ps.setString(6, user.createdAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        } catch (SQLException e) {
            if (SqlErrors.isUniqueViolation(e)) {
                throw new DuplicateUsernameException();
            }
            throw new DataAccessException("Cannot create user", e);
        }
    }

    private static User map(ResultSet rs) throws SQLException {
        return new User(rs.getLong("id"), rs.getString("username"),
                decode(rs.getString("password_hash")), decode(rs.getString("password_salt")),
                rs.getInt("iterations"), decode(rs.getString("key_salt")), rs.getString("created_at"));
    }

    private static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static byte[] decode(String text) {
        return Base64.getDecoder().decode(text);
    }

    /** Raised when the username is already taken (race-safe check backed by the UNIQUE constraint). */
    public static class DuplicateUsernameException extends RuntimeException {
        public DuplicateUsernameException() {
            super("Username already exists");
        }
    }
}
