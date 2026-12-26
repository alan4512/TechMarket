package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * Completed orders of one day or one month, for the charts of the Reports page.
 *
 * @param period  the day as YYYY-MM-DD, or the month as YYYY-MM
 * @param orders  the number of completed orders in the period
 * @param revenue the sum of their stored totals
 */
public record SalesPoint(String period, int orders, BigDecimal revenue) {
}
