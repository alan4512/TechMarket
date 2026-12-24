package kg.ecla.techmarket.model;

/** Stock level of a product, derived from its quantity and minimum stock. */
public enum StockStatus {
    IN_STOCK("In stock"),
    LOW_STOCK("Low stock"),
    OUT_OF_STOCK("Out of stock");

    private final String label;

    StockStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Out of stock at 0, low stock at or below the minimum, otherwise in stock. */
    public static StockStatus of(int quantity, int minimumStock) {
        if (quantity == 0) {
            return OUT_OF_STOCK;
        }
        return quantity <= minimumStock ? LOW_STOCK : IN_STOCK;
    }
}
