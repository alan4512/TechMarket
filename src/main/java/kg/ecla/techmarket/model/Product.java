package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * A row of the products table joined with its category name.
 * Price is a {@link BigDecimal} with 2 decimals, because binary doubles cannot represent cents exactly.
 * {@code lowStockThreshold} is the "minimum stock" shown in the UI.
 */
public record Product(long id, String name, long categoryId, String categoryName, BigDecimal price,
                      int quantity, int lowStockThreshold, String createdAt) {

    public StockStatus stockStatus() {
        return StockStatus.of(quantity, lowStockThreshold);
    }
}
