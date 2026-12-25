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
import kg.ecla.techmarket.model.User;

/** SQL access for the users table. TechMarket has a single administrator account. */
public class UserDao {

    private final Database database;

    public UserDao(Database database) {
        this.database = database;
    }

    public boolean anyUserExists() {
        try (Connection c = database.getConnection()) {
            return anyUserExists(c);
        } catch (SQLException e) {
            throw new DataAccessException("Cannot check users", e);
        }
    }

    /** Normally 0 or 1; more only in a database created before the one-account rule (accounts are never deleted). */
    public int countUsers() {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Cannot count users", e);
        }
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

    /**
     * Inserts the administrator account, only if the users table is still empty.
     * <p>
     * The check and the INSERT run in one transaction that starts with BEGIN IMMEDIATE, which takes SQLite's
     * write lock before the check. If two copies of the app register at the same moment, the second one waits
     * for that lock, then finds the first account and is refused. The trigger {@code users_single_admin}
     * enforces the same rule inside SQLite for any other INSERT.
     *
     * @return the generated id
     * @throws RegistrationClosedException if an account already exists
     */
    public long insertFirstUser(User user) {
        try (Connection c = database.getConnection()) {
            execute(c, "BEGIN IMMEDIATE");
            try {
                if (anyUserExists(c)) {
                    throw new RegistrationClosedException();
                }
                long id = insert(c, user);
                execute(c, "COMMIT");
                return id;
            } catch (RuntimeException | SQLException e) {
                rollback(c, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot create user", e);
        }
    }

    private static boolean anyUserExists(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT EXISTS(SELECT 1 FROM users)");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        }
    }

    private static long insert(Connection c, User user) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, password_salt, iterations, key_salt, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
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
        }
    }

    /** BEGIN, COMMIT and ROLLBACK are fixed text, but they go through PreparedStatement like all other SQL. */
    private static void execute(Connection c, String sql) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.execute();
        }
    }

    /** Undoes the open transaction; a failure here is attached to the original error instead of hiding it. */
    private static void rollback(Connection c, Exception cause) {
        try {
            execute(c, "ROLLBACK");
        } catch (SQLException e) {
            cause.addSuppressed(e);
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

    /** Raised when an account already exists: TechMarket allows only one (the administrator). */
    public static class RegistrationClosedException extends RuntimeException {
        public RegistrationClosedException() {
            super("An account already exists");
        }
    }
}
