package kg.ecla.techmarket.model;

import kg.ecla.techmarket.util.Messages;

/**
 * Status of an order, stored by name in {@code orders.status}; the schema allows exactly these three values.
 * TechMarket saves every new order as COMPLETED, and cancelling it makes it CANCELLED. PENDING has been
 * allowed by the schema from the start, but the app never creates it; it is here so that such a row can be shown.
 */
public enum OrderStatus {
    PENDING("order.status.pending"),
    COMPLETED("order.status.completed"),
    CANCELLED("order.status.cancelled");

    private final String labelKey;

    OrderStatus(String labelKey) {
        this.labelKey = labelKey;
    }

    /** The name to show, in the current language. */
    public String label() {
        return Messages.get(labelKey);
    }
}
