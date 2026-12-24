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

/** Registration, login and logout rules. Passwords are handled as char[] and wiped after use. */
public class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final String INVALID_CREDENTIALS = "Invalid username or password";
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");

    private final UserDao userDao;
    private final LoginLockout lockout;

    public AuthService(UserDao userDao, LoginLockout lockout) {
        this.userDao = userDao;
        this.lockout = lockout;
    }

    public boolean hasUsers() {
        return userDao.anyUserExists();
    }

    public LoginLockout lockout() {
        return lockout;
    }

    public void register(String username, char[] password, char[] confirm) throws AuthException {
        try {
            String name = username == null ? "" : username.trim();
            validateRegistration(name, password, confirm);
            byte[] passwordSalt = PasswordUtil.newSalt();
            // The key salt MUST differ from the password salt, otherwise the stored hash would equal the AES key.
            byte[] keySalt = PasswordUtil.newSalt();
            byte[] hash = PasswordUtil.pbkdf2(password, passwordSalt, PasswordUtil.ITERATIONS);
            userDao.insert(new User(0, name, hash, passwordSalt, PasswordUtil.ITERATIONS, keySalt,
                    LocalDate.now().toString()));
        } catch (UserDao.DuplicateUsernameException e) {
            throw new AuthException("This username is already taken");
        } finally {
            wipe(password, confirm);
        }
    }

    private void validateRegistration(String name, char[] password, char[] confirm) throws AuthException {
        if (!USERNAME.matcher(name).matches()) {
            throw new AuthException("Username must be 3-30 characters: letters, digits, '.', '_' or '-'");
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw new AuthException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (!Arrays.equals(password, confirm)) {
            throw new AuthException("Passwords do not match");
        }
        if (userDao.usernameExists(name)) {
            throw new AuthException("This username is already taken");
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
        return lockout.isLocked() ? lockedException() : new AuthException(INVALID_CREDENTIALS);
    }

    private AuthException lockedException() {
        long seconds = lockout.remainingSeconds();
        return new AuthException("Too many failed attempts. Try again in " + seconds + " seconds", seconds);
    }

    private static void wipe(char[]... arrays) {
        for (char[] a : arrays) {
            if (a != null) {
                Arrays.fill(a, '\0');
            }
        }
    }
}
