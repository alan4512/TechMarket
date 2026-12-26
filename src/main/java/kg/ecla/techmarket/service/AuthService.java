package kg.ecla.techmarket.service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.LoginLockout;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.util.Messages;

/**
 * Registration, login and logout rules. Passwords are handled as char[] and wiped after use.
 * TechMarket has one administrator account: registration is possible only while no account exists.
 */
public class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    /** Keys of messages. */
    public static final String INVALID_CREDENTIALS = "auth.invalidCredentials";
    public static final String REGISTRATION_CLOSED = "auth.registrationClosed";
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");

    private final UserDao userDao;
    private final LoginLockout lockout;

    public AuthService(UserDao userDao, LoginLockout lockout) {
        this.userDao = userDao;
        this.lockout = lockout;
    }

    /** True once the administrator account exists; registration is then closed for good. */
    public boolean hasUsers() {
        return userDao.anyUserExists();
    }

    /** Normally 0 or 1. More only in a database from a version before the one-account rule. */
    public int accountCount() {
        return userDao.countUsers();
    }

    public LoginLockout lockout() {
        return lockout;
    }

    /**
     * Creates the administrator account. Refused once any account exists.
     * This first check gives a quick answer; the DAO repeats it inside a write transaction and a trigger in
     * SQLite enforces it, so even two app windows registering at the same moment cannot create two accounts.
     *
     * @throws RegistrationClosedException if an account already exists
     * @throws AuthException               if the username or the password is not accepted
     */
    public void register(String username, char[] password, char[] confirm) throws AuthException {
        try {
            if (hasUsers()) {
                throw new RegistrationClosedException();
            }
            String name = username == null ? "" : username.trim();
            validateRegistration(name, password, confirm);
            byte[] passwordSalt = PasswordUtil.newSalt();
            // The key salt MUST differ from the password salt, otherwise the stored hash would equal the AES key.
            byte[] keySalt = PasswordUtil.newSalt();
            byte[] hash = PasswordUtil.pbkdf2(password, passwordSalt, PasswordUtil.ITERATIONS);
            userDao.insertFirstUser(new User(0, name, hash, passwordSalt, PasswordUtil.ITERATIONS, keySalt,
                    LocalDate.now().toString()));
        } catch (UserDao.RegistrationClosedException e) {
            throw new RegistrationClosedException();
        } finally {
            wipe(password, confirm);
        }
    }

    private static void validateRegistration(String name, char[] password, char[] confirm) throws AuthException {
        if (!USERNAME.matcher(name).matches()) {
            throw new AuthException(Messages.get("auth.usernameInvalid"));
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw new AuthException(Messages.get("auth.passwordTooShort", MIN_PASSWORD_LENGTH));
        }
        if (!Arrays.equals(password, confirm)) {
            throw new AuthException(Messages.get("auth.passwordsDiffer"));
        }
    }

    /**
     * Verifies credentials and opens the {@link Session}. The same generic message is returned for an
     * unknown user and a wrong password, and a dummy hash is computed for unknown users so timing
     * does not reveal which usernames exist.
     */
    public User login(String username, char[] password) throws AuthException {
        try {
            if (lockout.isLocked()) {
                throw lockedException();
            }
            Optional<User> found = userDao.findByUsername(username == null ? "" : username.trim());
            if (found.isEmpty()) {
                PasswordUtil.pbkdf2(password, PasswordUtil.newSalt(), PasswordUtil.ITERATIONS);
                throw failedAttempt();
            }
            User user = found.get();
            if (!PasswordUtil.verify(password, user.passwordSalt(), user.iterations(), user.passwordHash())) {
                throw failedAttempt();
            }
            lockout.recordSuccess();
            byte[] key = PasswordUtil.pbkdf2(password, user.keySalt(), user.iterations());
            Session.start(user, key);
            return user;
        } finally {
            wipe(password);
        }
    }

    public void logout() {
        Session.clear();
    }

    private AuthException failedAttempt() {
        lockout.recordFailure();
        return lockout.isLocked() ? lockedException() : new AuthException(Messages.get(INVALID_CREDENTIALS));
    }

    private AuthException lockedException() {
        long seconds = lockout.remainingSeconds();
        return new AuthException(Messages.get("auth.locked", seconds), seconds);
    }

    private static void wipe(char[]... arrays) {
        for (char[] a : arrays) {
            if (a != null) {
                Arrays.fill(a, '\0');
            }
        }
    }

    /** The administrator account exists already, so no other one can be registered. */
    public static final class RegistrationClosedException extends AuthException {
        RegistrationClosedException() {
            super(Messages.get(REGISTRATION_CLOSED));
        }
    }
}
