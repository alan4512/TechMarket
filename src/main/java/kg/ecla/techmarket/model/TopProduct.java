package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * A product ranked by the units sold in completed orders.
 *
 * @param revenue the sum of quantity × unit price of its order lines, at the prices the orders stored
 */
public record TopProduct(long productId, String name, int units, BigDecimal revenue) {
}
