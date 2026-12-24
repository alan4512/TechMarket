package kg.ecla.techmarket.service;

/** A user-facing authentication or validation problem. The message is safe to show in the UI. */
public class AuthException extends Exception {

    private final long lockedSeconds;

    public AuthException(String message) {
        this(message, 0);
    }

    public AuthException(String message, long lockedSeconds) {
        super(message);
        this.lockedSeconds = lockedSeconds;
    }

    /** Seconds the login stays locked, or 0 if this error is not a lockout. */
    public long lockedSeconds() {
        return lockedSeconds;
    }
}
