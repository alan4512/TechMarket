package kg.ecla.techmarket.db;

import kg.ecla.techmarket.util.Messages;

/** A file is not a complete TechMarket database that this version can use; {@link #reason()} says why. */
public class InvalidDatabaseException extends Exception {

    /** Each reason has a sentence that is safe to show to the user. */
    public enum Reason {
        NOT_A_DATABASE("backup.reason.notADatabase"),
        DAMAGED("backup.reason.damaged"),
        OTHER_VERSION("backup.reason.otherVersion"),
        MISSING_TABLES("backup.reason.missingTables"),
        DIFFERENT_TABLES("backup.reason.differentTables"),
        UNKNOWN_TRIGGER("backup.reason.unknownTrigger"),
        BROKEN_REFERENCES("backup.reason.brokenReferences"),
        NO_ACCOUNT("backup.reason.noAccount");

        private final String textKey;

        Reason(String textKey) {
            this.textKey = textKey;
        }

        public String text() {
            return Messages.get(textKey);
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
