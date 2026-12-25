package kg.ecla.techmarket.model;

import java.util.List;

/**
 * Everything the order details window shows: the order, its customer (phone and address decrypted with the
 * signed-in user's key, see {@code CustomerDao}) and its lines with the prices stored in the order.
 */
public record OrderDetails(Order order, Customer customer, List<OrderItem> items) {

    public OrderDetails {
        items = List.copyOf(items);
    }

    /** Only the order id, so that no customer data can end up in a log or error message. */
    @Override
    public String toString() {
        return "OrderDetails[orderId=" + order.id() + "]";
    }
}
