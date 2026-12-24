package kg.ecla.techmarket.db;

/** A database constraint rejected the change; {@link #type()} says which kind. */
public class ConstraintViolationException extends DataAccessException {

    /** UNIQUE also covers primary keys; OTHER covers CHECK and NOT NULL. */
    public enum Type { UNIQUE, FOREIGN_KEY, OTHER }

    private final Type type;

    public ConstraintViolationException(String message, Throwable cause, Type type) {
        super(message, cause);
        this.type = type;
    }

    public Type type() {
        return type;
    }
}
