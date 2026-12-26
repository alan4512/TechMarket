package kg.ecla.techmarket.db;

/** A file is not a complete TechMarket database that this version can use; {@link #reason()} says why. */
public class InvalidDatabaseException extends Exception {

    /** Each reason has a sentence that is safe to show to the user. */
    public enum Reason {
        NOT_A_DATABASE("The file is not a TechMarket backup."),
        DAMAGED("The file is damaged or incomplete."),
        OTHER_VERSION("The file comes from a version of TechMarket that does not work with this one."),
        MISSING_TABLES("The file is not a complete TechMarket backup: some of its tables are missing."),
        DIFFERENT_TABLES("The tables in the file are not the ones that this version of TechMarket uses."),
        UNKNOWN_TRIGGER("The file contains automatic actions (triggers) that do not belong to TechMarket."),
        BROKEN_REFERENCES("Some records in the file refer to records that do not exist."),
        NO_ACCOUNT("The file has no administrator account, so nobody could sign in.");

        private final String text;

        Reason(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    private final Reason reason;

    /** @param detail technical, for developers only; the user sees {@link Reason#text()} */
    public InvalidDatabaseException(Reason reason, String detail) {
        super(reason + ": " + detail);
        this.reason = reason;
    }

    public InvalidDatabaseException(Reason reason, Throwable cause) {
        super(reason + ": " + cause.getMessage(), cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
