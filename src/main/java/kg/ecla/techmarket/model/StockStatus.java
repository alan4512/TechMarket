package kg.ecla.techmarket.model;

import kg.ecla.techmarket.util.Messages;

/** Stock level of a product, derived from its quantity and minimum stock. */
public enum StockStatus {
    IN_STOCK("stock.in"),
    LOW_STOCK("stock.low"),
    OUT_OF_STOCK("stock.out");

    private final String labelKey;

    StockStatus(String labelKey) {
        this.labelKey = labelKey;
    }

    /** The name to show, in the current language. */
    public String label() {
        return Messages.get(labelKey);
    }

    /** Out of stock at 0, low stock at or below the minimum, otherwise in stock. */
    public static StockStatus of(int quantity, int minimumStock) {
        if (quantity == 0) {
            return OUT_OF_STOCK;
        }
        return quantity <= minimumStock ? LOW_STOCK : IN_STOCK;
    }
}
