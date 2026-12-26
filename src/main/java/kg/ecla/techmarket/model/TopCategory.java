package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * A category ranked by the units its products sold in completed orders.
 *
 * @param revenue the sum of quantity × unit price of those order lines, at the prices the orders stored
 */
public record TopCategory(long categoryId, String name, int units, BigDecimal revenue) {
}
