package kg.ecla.techmarket.db;

import java.sql.SQLException;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/** Turns SQLite errors into {@link DataAccessException}s that the service layer can react to. */
public final class SqlErrors {

    private SqlErrors() {
    }

    /** Wraps the error; constraint failures become {@link ConstraintViolationException} with their type. */
    public static DataAccessException translate(String message, SQLException e) {
        ConstraintViolationException.Type type = constraintType(e);
        return type == null ? new DataAccessException(message, e) : new ConstraintViolationException(message, e, type);
    }

    public static boolean isUniqueViolation(SQLException e) {
        return constraintType(e) == ConstraintViolationException.Type.UNIQUE;
    }

    /** @return the kind of constraint that failed, or null if the error is not a constraint failure */
    static ConstraintViolationException.Type constraintType(SQLException e) {
        if (!(e instanceof SQLiteException sqlite)) {
            return null;
        }
        SQLiteErrorCode code = sqlite.getResultCode();
        if (code == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE || code == SQLiteErrorCode.SQLITE_CONSTRAINT_PRIMARYKEY) {
            return ConstraintViolationException.Type.UNIQUE;
        }
        // ON DELETE RESTRICT is enforced by an internal trigger, so a blocked delete arrives as
        // SQLITE_CONSTRAINT_TRIGGER; only SQLite's message tells that it was a foreign key.
        if (code == SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY
                || String.valueOf(e.getMessage()).contains("FOREIGN KEY constraint failed")) {
            return ConstraintViolationException.Type.FOREIGN_KEY;
        }
        return code.name().startsWith("SQLITE_CONSTRAINT") ? ConstraintViolationException.Type.OTHER : null;
    }
}
