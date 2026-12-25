package kg.ecla.techmarket.model;

/**
 * A customer with the phone and address in plain text, as the rest of the app sees them.
 * In the database the phone and address exist only AES-GCM encrypted; {@code CustomerDao} encrypts and
 * decrypts them. {@code email} and {@code address} are optional and may be null.
 *
 * @param sensitiveDataUnavailable true when the stored phone and address could not be decrypted with the
 *        signed-in user's key (encrypted by another account, or changed outside the app); both are then null
 */
public record Customer(long id, String name, String phone, String email, String address, String createdAt,
                       boolean sensitiveDataUnavailable) {

    /** Only the id: the default record toString() would print personal data into any log or error message. */
    @Override
    public String toString() {
        return "Customer[id=" + id + "]";
    }
}
