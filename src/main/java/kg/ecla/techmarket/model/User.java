package kg.ecla.techmarket.model;

/** A row of the users table. Hash and salts are raw bytes (Base64 in the database). */
public record User(long id, String username, byte[] passwordHash, byte[] passwordSalt,
                   int iterations, byte[] keySalt, String createdAt) {
}
