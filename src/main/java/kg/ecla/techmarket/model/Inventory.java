package kg.ecla.techmarket.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * The stock as it is now. It does not depend on the date filter of the Reports page.
 *
 * @param value    the sum of price × quantity of all products; zero when there is nothing in stock
 * @param units    the sum of the quantities of all products
 * @param lowStock every product at or below its minimum stock, the smallest quantity first
 */
public record Inventory(BigDecimal value, long units, List<LowStockItem> lowStock) {
}
