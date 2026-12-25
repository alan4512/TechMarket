package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * A row of the orders table joined with its customer's name.
 *
 * @param orderDate the date the order was created, stored as YYYY-MM-DD like the other dates of the app
 * @param total     the total stored when the order was created; later price changes do not affect it
 * @param itemCount the number of units in the order (the sum of the quantities of its lines)
 */
public record Order(long id, long customerId, String customerName, String orderDate, BigDecimal total,
                    OrderStatus status, int itemCount) {

    /** How order numbers are shown, for example "#12". */
    public String number() {
        return "#" + id;
    }

    public boolean isCancelled() {
        return status == OrderStatus.CANCELLED;
    }

    /** Only the id: the default record toString() would print the customer's name into any log or error message. */
    @Override
    public String toString() {
        return "Order[id=" + id + "]";
    }
}
