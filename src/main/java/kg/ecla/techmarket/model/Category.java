package kg.ecla.techmarket.model;

/** A product category. {@code description} is optional and may be null. */
public record Category(long id, String name, String description) {
}
