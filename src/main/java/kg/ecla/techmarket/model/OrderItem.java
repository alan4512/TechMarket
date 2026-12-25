package kg.ecla.techmarket.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * One line of an order: a product, how many, and the price of one.
 * In a saved order the unit price is the one stored when the order was created, not the product's current price.
 * In the "New order" window it is the product's current price, which is checked again when the order is saved.
 */
public record OrderItem(long productId, String productName, int quantity, BigDecimal unitPrice) {

    /** Unit price times quantity; exact, because prices are BigDecimal with 2 decimals. */
    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    /** The sum of the subtotals: the total of an order with these lines. */
    public static BigDecimal totalOf(List<OrderItem> items) {
        return items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
