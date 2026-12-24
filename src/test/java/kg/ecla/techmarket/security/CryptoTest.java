package kg.ecla.techmarket.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class CryptoTest {

    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);

    @Test
    void roundTripRestoresPlaintext() {
        String cipher = Crypto.encrypt("+996 555 123 456", key);
        assertFalse(cipher.contains("555"));
        assertEquals("+996 555 123 456", Crypto.decrypt(cipher, key));
    }

    @Test
    void randomIvMakesEqualPlaintextsDifferent() {
        assertNotEquals(Crypto.encrypt("Bishkek", key), Crypto.encrypt("Bishkek", key));
    }

    @Test
    void storedValueHasIvAndTag() {
        byte[] raw = Base64.getDecoder().decode(Crypto.encrypt("abc", key));
        assertEquals(12 + 3 + 16, raw.length); // IV + plaintext bytes + 128-bit tag
    }

    @Test
    void wrongKeyIsRejected() {
        String cipher = Crypto.encrypt("secret address", key);
        byte[] otherKey = PasswordUtil.pbkdf2("password2".toCharArray(), PasswordUtil.newSalt(), 1000);
        assertThrows(CryptoException.class, () -> Crypto.decrypt(cipher, otherKey));
    }

    @Test
    void tamperedCiphertextIsRejected() {
        byte[] raw = Base64.getDecoder().decode(Crypto.encrypt("secret address", key));
        raw[raw.length - 1] ^= 1;
        String tampered = Base64.getEncoder().encodeToString(raw);
        assertThrows(CryptoException.class, () -> Crypto.decrypt(tampered, key));
    }
}
