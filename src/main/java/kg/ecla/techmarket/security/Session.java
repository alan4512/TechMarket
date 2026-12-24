package kg.ecla.techmarket.security;

import java.util.Arrays;

import kg.ecla.techmarket.model.User;

/**
 * Holds the signed-in user and the AES key (derived from the password) in memory only.
 * {@link #clear()} wipes both; it is called on logout and when the application closes.
 */
public final class Session {

    private static User user;
    private static byte[] encryptionKey;

    private Session() {
    }

    public static synchronized void start(User signedInUser, byte[] key) {
        clear();
        user = signedInUser;
        encryptionKey = key;
    }

    public static synchronized User user() {
        return user;
    }

    public static synchronized byte[] encryptionKey() {
        if (encryptionKey == null) {
            throw new IllegalStateException("No active session");
        }
        return encryptionKey;
    }

    public static synchronized boolean isActive() {
        return user != null;
    }

    public static synchronized void clear() {
        if (encryptionKey != null) {
            Arrays.fill(encryptionKey, (byte) 0);
        }
        encryptionKey = null;
        user = null;
    }
}
