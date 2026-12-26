package kg.ecla.techmarket.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.security.Crypto;
import kg.ecla.techmarket.security.CryptoException;
import kg.ecla.techmarket.util.Messages;

/**
 * SQL access for the customers table. The phone and address are encrypted here, right before they are
 * written, and decrypted right after they are read (AES-GCM, see {@link Crypto}). So the database only
 * ever holds ciphertext for them, and the rest of the app only ever sees plain text.
 * Name and email stay in plain text, so that they can be searched with SQL.
 */
public class CustomerDao {

    private static final String SELECT_CUSTOMER =
            "SELECT id, name, email, phone_enc, address_enc, created_at FROM customers ";

    private final Database database;
    private final Supplier<byte[]> sessionKey;

    /**
     * @param sessionKey the signed-in user's AES key, in the app {@code Session::encryptionKey}. It is asked
     *                   for on every call and never kept, so after logout nothing can be read or written.
     */
    public CustomerDao(Database database, Supplier<byte[]> sessionKey) {
        this.database = database;
        this.sessionKey = sessionKey;
    }

    /**
     * Customers whose name or email contains {@code query} (case-insensitive in any alphabet; blank means all),
     * sorted by name. The phone and address are not searched: they are encrypted with a random IV, so the
     * database cannot compare them.
     */
    public List<Customer> search(String query) {
        String sql = SELECT_CUSTOMER
                + "WHERE unicode_lower(name) LIKE ? ESCAPE '\\' OR unicode_lower(email) LIKE ? ESCAPE '\\' "
                + "ORDER BY unicode_lower(name), id";
        byte[] key = key();
        String pattern = LikePatterns.contains(query);
        List<Customer> customers = new ArrayList<>();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    customers.add(map(rs, key));
                }
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customers.search"), e);
        }
        return customers;
    }

    public Optional<Customer> findById(long id) {
        byte[] key = key();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_CUSTOMER + "WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs, key)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customer.load"), e);
        }
    }

    /** Number of orders that belong to the customer. */
    public int countOrders(long customerId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM orders WHERE customer_id = ?")) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customer.countOrders"), e);
        }
    }

    /** Encrypts the phone and address and inserts the customer. @return the generated id */
    public long insert(Customer customer) {
        String sql = "INSERT INTO customers (name, email, phone_enc, address_enc, created_at) VALUES (?, ?, ?, ?, ?)";
        byte[] key = key();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, customer.name());
            ps.setString(2, customer.email());
            ps.setString(3, encrypt(customer.phone(), key));
            ps.setString(4, encrypt(customer.address(), key));
            ps.setString(5, customer.createdAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customer.create"), e);
        }
    }

    /**
     * Encrypts the phone and address again (with a new random IV) and updates everything except
     * id and created_at. @return false if the customer no longer exists
     */
    public boolean update(Customer customer) {
        String sql = "UPDATE customers SET name = ?, email = ?, phone_enc = ?, address_enc = ? WHERE id = ?";
        byte[] key = key();
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, customer.name());
            ps.setString(2, customer.email());
            ps.setString(3, encrypt(customer.phone(), key));
            ps.setString(4, encrypt(customer.address(), key));
            ps.setLong(5, customer.id());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customer.update"), e);
        }
    }

    /**
     * @return false if the customer did not exist. A customer with orders is protected by the foreign key
     *         (ON DELETE RESTRICT) and raises a FOREIGN_KEY {@code ConstraintViolationException}.
     */
    public boolean delete(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM customers WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw SqlErrors.translate(Messages.get("db.customer.delete"), e);
        }
    }

    private byte[] key() {
        try {
            return sessionKey.get();
        } catch (IllegalStateException e) {
            // Never fall back to storing or showing anything unencrypted.
            throw new DataAccessException(Messages.get("db.customer.signedOut"), e);
        }
    }

    private static String encrypt(String plainText, byte[] key) {
        if (plainText == null) {
            return null;
        }
        try {
            return Crypto.encrypt(plainText, key);
        } catch (CryptoException e) {
            throw new DataAccessException(Messages.get("db.customer.encrypt"), e);
        }
    }

    /**
     * If the phone or address cannot be decrypted (another account's key, or the value was changed outside
     * the app, which the GCM tag detects), neither is shown: the customer is marked instead, and its
     * ciphertext never leaves this class.
     */
    private static Customer map(ResultSet rs, byte[] key) throws SQLException {
        String phone = null;
        String address = null;
        boolean unavailable = false;
        try {
            phone = decrypt(rs.getString("phone_enc"), key);
            address = decrypt(rs.getString("address_enc"), key);
        } catch (CryptoException e) {
            phone = null;
            address = null;
            unavailable = true;
        }
        return new Customer(rs.getLong("id"), rs.getString("name"), phone, rs.getString("email"), address,
                rs.getString("created_at"), unavailable);
    }

    private static String decrypt(String stored, byte[] key) {
        return stored == null ? null : Crypto.decrypt(stored, key);
    }
}
