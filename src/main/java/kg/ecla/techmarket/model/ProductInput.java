package kg.ecla.techmarket.model;

/**
 * The raw values typed into the product form. They are kept as text so that
 * {@code ProductService} can validate them and produce a clear message for each field.
 */
public record ProductInput(String name, Long categoryId, String price, String quantity, String minStock) {
}
