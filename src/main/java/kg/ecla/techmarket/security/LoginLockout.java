package kg.ecla.techmarket.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Locks login for 30 seconds after 5 consecutive failed attempts. The clock is injectable for tests. */
public class LoginLockout {

    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofSeconds(30);

    private final Clock clock;
    private int failures;
    private Instant lockedUntil;

    public LoginLockout() {
        this(Clock.systemUTC());
    }

    public LoginLockout(Clock clock) {
        this.clock = clock;
    }

    public synchronized boolean isLocked() {
        return remainingSeconds() > 0;
    }

    /** Whole seconds left on the lock, rounded up; 0 when not locked. */
    public synchronized long remainingSeconds() {
        if (lockedUntil == null) {
            return 0;
        }
        long millis = Duration.between(clock.instant(), lockedUntil).toMillis();
        if (millis <= 0) {
            lockedUntil = null;
            return 0;
        }
        return (millis + 999) / 1000;
    }

    public synchronized void recordFailure() {
        failures++;
        if (failures >= MAX_FAILURES) {
            lockedUntil = clock.instant().plus(LOCK_DURATION);
            failures = 0;
        }
    }

    public synchronized void recordSuccess() {
        failures = 0;
        lockedUntil = null;
    }
}
