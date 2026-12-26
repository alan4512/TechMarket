package kg.ecla.techmarket.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the Reports page shows for one date filter. Only COMPLETED orders count as sales: cancelled
 * (and pending) orders appear only in the order counts. The inventory is the current one, whatever the filter.
 *
 * @param from            the first day included, or null for all time
 * @param to              the last day included (today), or null for all time
 * @param totalOrders     all orders in the period, whatever their status
 * @param completedOrders the completed orders in the period
 * @param cancelledOrders the cancelled orders in the period
 * @param revenue         the sum of the totals of the completed orders
 * @param unitsSold       the sum of the quantities of the lines of the completed orders
 * @param averageOrder    revenue / completed orders, rounded to cents; zero when there is no completed order
 * @param byMonth         whether {@code timeline} has one point per month (all time) or one per day
 * @param timeline        one point per day or month of the period, oldest first; periods without sales are zero
 * @param inventory       the stock at the moment the report was read
 */
public record SalesReport(ReportPeriod period, LocalDate from, LocalDate to,
                          int totalOrders, int completedOrders, int cancelledOrders,
                          BigDecimal revenue, int unitsSold, BigDecimal averageOrder,
                          boolean byMonth, List<SalesPoint> timeline,
                          List<TopProduct> topProducts, List<TopCategory> topCategories,
                          List<TopCustomer> topCustomers, Inventory inventory) {

    public boolean hasSales() {
        return completedOrders > 0;
    }
}
