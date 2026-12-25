package kg.ecla.techmarket.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Base64;

import kg.ecla.techmarket.security.PasswordUtil;

/**
 * Builds databases the way TechMarket versions before the one-account rule could leave them,
 * to test that the new version keeps their accounts and data.
 */
public final class OldDatabases {

    /** Fewer PBKDF2 iterations than the app uses, only to keep tests fast; login reads the count from the row. */
    private static final int ITERATIONS = 1_000;

    private OldDatabases() {
    }

    /**
     * Adds one more account as an older version could, without the trigger. Then opens the database the way
     * the new version does at its next start ({@link Database#initSchema()}), which creates the trigger again.
     */
    public static void addAccountFromBeforeTheOneAccountRule(Database db, String username, String password)
            throws SQLException {
        try (Connection c = db.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("DROP TRIGGER IF EXISTS users_single_admin")) {
                ps.execute();
            }
            byte[] passwordSalt = PasswordUtil.newSalt();
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO users "
                    + "(username, password_hash, password_salt, iterations, key_salt, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, '2026-12-24')")) {
                ps.setString(1, username);
                ps.setString(2, base64(PasswordUtil.pbkdf2(password.toCharArray(), passwordSalt, ITERATIONS)));
                ps.setString(3, base64(passwordSalt));
                ps.setInt(4, ITERATIONS);
                ps.setString(5, base64(PasswordUtil.newSalt()));
                ps.executeUpdate();
            }
        }
        db.initSchema();
    }

    private static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
