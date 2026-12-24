package kg.ecla.techmarket.security;

/** Thrown when encryption or decryption fails (wrong key, corrupted or tampered data). */
public class CryptoException extends RuntimeException {

    public CryptoException(String message, Throwable cause) {
        super(message, cause);
    }
}
