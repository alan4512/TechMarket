package kg.ecla.techmarket.db;

/** Unchecked wrapper for {@link java.sql.SQLException} so callers need not declare it everywhere. */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
