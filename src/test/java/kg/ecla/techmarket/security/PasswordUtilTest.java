package kg.ecla.techmarket.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {

    @Test
    void sameInputGivesSameHashAndVerifies() {
        byte[] salt = PasswordUtil.newSalt();
        byte[] hash = PasswordUtil.pbkdf2("secret123".toCharArray(), salt, PasswordUtil.ITERATIONS);
        assertEquals(32, hash.length);
        assertArrayEquals(hash, PasswordUtil.pbkdf2("secret123".toCharArray(), salt, PasswordUtil.ITERATIONS));
        assertTrue(PasswordUtil.verify("secret123".toCharArray(), salt, PasswordUtil.ITERATIONS, hash));
        assertFalse(PasswordUtil.verify("secret124".toCharArray(), salt, PasswordUtil.ITERATIONS, hash));
    }

    @Test
    void differentSaltsGiveDifferentHashes() {
        byte[] a = PasswordUtil.pbkdf2("secret123".toCharArray(), PasswordUtil.newSalt(), 1000);
        byte[] b = PasswordUtil.pbkdf2("secret123".toCharArray(), PasswordUtil.newSalt(), 1000);
        assertFalse(Arrays.equals(a, b));
    }

    @Test
    void usesRequiredIterationCount() {
        assertEquals(600_000, PasswordUtil.ITERATIONS);
    }
}
