package kg.ecla.techmarket.model;

/**
 * Status of an order, stored by name in {@code orders.status}; the schema allows exactly these three values.
 * TechMarket saves every new order as COMPLETED, and cancelling it makes it CANCELLED. PENDING has been
 * allowed by the schema from the start, but the app never creates it; it is here so that such a row can be shown.
 */
public enum OrderStatus {
    PENDING("Pending"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
