package kg.ecla.techmarket.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LoginLockoutTest {

    /** Manually advanced clock so the test does not sleep for 30 seconds. */
    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public Instant instant() { return now; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    @Test
    void locksAfterFiveFailuresForThirtySeconds() {
        TestClock clock = new TestClock();
        LoginLockout lockout = new LoginLockout(clock);
        for (int i = 0; i < 4; i++) {
            lockout.recordFailure();
        }
        assertFalse(lockout.isLocked());
        lockout.recordFailure();
        assertTrue(lockout.isLocked());
        assertEquals(30, lockout.remainingSeconds());

        clock.advance(Duration.ofSeconds(29));
        assertTrue(lockout.isLocked());
        clock.advance(Duration.ofSeconds(1));
        assertFalse(lockout.isLocked());
    }

    @Test
    void successResetsConsecutiveFailures() {
        LoginLockout lockout = new LoginLockout(new TestClock());
        for (int i = 0; i < 4; i++) {
            lockout.recordFailure();
        }
        lockout.recordSuccess();
        lockout.recordFailure();
        assertFalse(lockout.isLocked());
    }
}
