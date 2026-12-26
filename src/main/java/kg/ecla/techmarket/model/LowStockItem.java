package kg.ecla.techmarket.model;

/** A product whose stock is at or below its low-stock threshold. */
public record LowStockItem(long productId, String productName, String categoryName, int quantity, int threshold) {

    /** Out of stock at 0, otherwise low stock. */
    public StockStatus status() {
        return StockStatus.of(quantity, threshold);
    }
}
