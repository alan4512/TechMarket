package kg.ecla.techmarket.model;

/** One row of the "recent orders" list (orders JOIN customers). */
public record RecentOrder(long orderId, String customerName, String orderDate, double total, String status) {
}
