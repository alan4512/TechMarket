package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.ReportDao;
import kg.ecla.techmarket.dao.SalesData;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.SalesReport;
import kg.ecla.techmarket.model.TopCategory;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;

/**
 * The report rules on a real temporary database, with "today" fixed at 2026-03-15: which orders each date filter
 * takes, the sums, the average, the timeline without gaps, and that cancelled orders never count as sales.
 */
class ReportServiceTest {

    private static final LocalDate TODAY = LocalDate.parse("2026-03-15");

    @TempDir Path tempDir;
    private Database database;
    private ReportService reports;
    private SalesData sales;
    private SalesData.Item laptop;
    private SalesData.Item mouse;
    private SalesData.Item cable;
    private long aigul;
    private long bakyt;
    private long chynara;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database(tempDir.resolve("reports.db"));
        database.initSchema();
        reports = serviceOn(TODAY);
        sales = new SalesData(database);
        laptop = sales.product("Laptop", "1199.99");
        mouse = sales.product("Mouse", "25.50");
        cable = sales.product("Cable", "0.10");
        aigul = sales.customer("Айгуль Бекова");
        bakyt = sales.customer("Bakyt Asanov");
        chynara = sales.customer("Chynara");
    }

    private ReportService serviceOn(LocalDate today) {
        Clock clock = Clock.fixed(Instant.parse(today + "T12:00:00Z"), ZoneOffset.UTC);
        return new ReportService(new ReportDao(database), clock);
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    /** One order on each side of every boundary, plus a cancelled order today. */
    private long[] ordersAroundEveryBoundary() {
        return new long[] {
            sales.order("2026-03-15", aigul, cable.times(1)),        // A today
            sales.order("2026-03-14", bakyt, mouse.times(1)),        // B
            sales.order("2026-03-09", aigul, mouse.times(2)),        // C first day of the last 7 days
            sales.order("2026-03-08", bakyt, cable.times(3)),        // D the day before it
            sales.order("2026-03-01", aigul, laptop.times(1)),       // E first day of this month
            sales.order("2026-02-28", bakyt, mouse.times(4)),        // F the day before it
            sales.order("2026-02-14", aigul, cable.times(5)),        // G first day of the last 30 days
            sales.order("2026-02-13", bakyt, laptop.times(2)),       // H the day before it
            sales.order("2025-11-03", aigul, mouse.times(1)),        // I months ago: all time only
            sales.order("2026-03-16", bakyt, cable.times(7)),        // J dated tomorrow: all time only
            sales.cancelledOrder("2026-03-15", chynara, laptop.times(3)), // K cancelled today
        };
    }

    private static void assertFigures(SalesReport report, int total, int completed, int cancelled,
                                      String revenue, int units, String average) {
        String period = report.period().label();
        assertEquals(total, report.totalOrders(), period + ": total orders");
        assertEquals(completed, report.completedOrders(), period + ": completed orders");
        assertEquals(cancelled, report.cancelledOrders(), period + ": cancelled orders");
        assertEquals(money(revenue), report.revenue(), period + ": revenue");
        assertEquals(units, report.unitsSold(), period + ": units sold");
        assertEquals(money(average), report.averageOrder(), period + ": average order value");
    }

    @Test
    void anEmptyDatabaseGivesZerosForEveryPeriodWithoutAnError() {
        for (ReportPeriod period : ReportPeriod.values()) {
            SalesReport report = reports.load(period);

            assertFigures(report, 0, 0, 0, "0.00", 0, "0.00");
            assertFalse(report.hasSales(), period.label());
            assertEquals(List.of(), report.topProducts(), period.label());
            assertEquals(List.of(), report.topCategories(), period.label());
            assertEquals(List.of(), report.topCustomers(), period.label());
            assertTrue(report.timeline().stream().allMatch(p -> p.orders() == 0), period.label());
        }
        // The day periods still have one (zero) point per day, so the chart axis shows the whole period.
        assertEquals(1, reports.load(ReportPeriod.TODAY).timeline().size());
        assertEquals(7, reports.load(ReportPeriod.LAST_7_DAYS).timeline().size());
        assertEquals(30, reports.load(ReportPeriod.LAST_30_DAYS).timeline().size());
        assertEquals(15, reports.load(ReportPeriod.THIS_MONTH).timeline().size());
        assertEquals(List.of(), reports.load(ReportPeriod.ALL_TIME).timeline(), "all time has no months to show");
    }

    @Test
    void everyDateFilterTakesExactlyTheOrdersOfItsDays() {
        ordersAroundEveryBoundary();

        // A, and K cancelled.
        assertFigures(reports.load(ReportPeriod.TODAY), 2, 1, 1, "0.10", 1, "0.10");
        // A B C, and K. 76.60 / 3 = 25.533…
        assertFigures(reports.load(ReportPeriod.LAST_7_DAYS), 4, 3, 1, "76.60", 4, "25.53");
        // A B C D E F G, and K. 1379.39 / 7 = 197.055…
        assertFigures(reports.load(ReportPeriod.LAST_30_DAYS), 8, 7, 1, "1379.39", 17, "197.06");
        // A B C D E, and K. 1276.89 / 5 = 255.378
        assertFigures(reports.load(ReportPeriod.THIS_MONTH), 6, 5, 1, "1276.89", 8, "255.38");
        // All ten completed orders, and K. 3805.57 / 10 = 380.557
        assertFigures(reports.load(ReportPeriod.ALL_TIME), 11, 10, 1, "3805.57", 27, "380.56");
    }

    @Test
    void eachPeriodNamesItsFirstAndLastDay() {
        assertEquals(List.of(TODAY, TODAY), range(ReportPeriod.TODAY));
        assertEquals(List.of(LocalDate.parse("2026-03-09"), TODAY), range(ReportPeriod.LAST_7_DAYS));
        assertEquals(List.of(LocalDate.parse("2026-02-14"), TODAY), range(ReportPeriod.LAST_30_DAYS));
        assertEquals(List.of(LocalDate.parse("2026-03-01"), TODAY), range(ReportPeriod.THIS_MONTH));
        SalesReport all = reports.load(ReportPeriod.ALL_TIME);
        assertNull(all.from());
        assertNull(all.to());
        assertTrue(all.byMonth());
        assertFalse(reports.load(ReportPeriod.LAST_30_DAYS).byMonth());
    }

    private List<LocalDate> range(ReportPeriod period) {
        SalesReport report = reports.load(period);
        return List.of(report.from(), report.to());
    }

    @Test
    void onTheFirstOfTheMonthThisMonthIsOneDayAndTheLastSevenDaysReachIntoTheMonthBefore() {
        sales.order("2026-02-28", aigul, mouse.times(1));
        sales.order("2026-03-01", bakyt, cable.times(1));
        ReportService firstOfMarch = serviceOn(LocalDate.parse("2026-03-01"));

        assertFigures(firstOfMarch.load(ReportPeriod.THIS_MONTH), 1, 1, 0, "0.10", 1, "0.10");
        SalesReport week = firstOfMarch.load(ReportPeriod.LAST_7_DAYS);
        assertEquals(LocalDate.parse("2026-02-23"), week.from());
        assertFigures(week, 2, 2, 0, "25.60", 2, "12.80");
    }

    @Test
    void aCancelledOrderIsExcludedFromEverySalesFigureOfThePeriod() {
        sales.order("2026-03-15", aigul, mouse.times(1));
        sales.cancelledOrder("2026-03-15", chynara, laptop.times(3), cable.times(9));

        SalesReport today = reports.load(ReportPeriod.TODAY);

        assertFigures(today, 2, 1, 1, "25.50", 1, "25.50");
        assertEquals(List.of(new SalesPoint("2026-03-15", 1, money("25.50"))), today.timeline());
        assertEquals(List.of(new TopProduct(mouse.id(), "Mouse", 1, money("25.50"))), today.topProducts());
        assertEquals(List.of(new TopCustomer(aigul, "Айгуль Бекова", 1, money("25.50"))), today.topCustomers());
    }

    @Test
    void onlyCancelledOrdersCountAsOrdersWithNoSalesAndAZeroAverage() {
        sales.cancelledOrder("2026-03-15", aigul, laptop.times(1));

        SalesReport today = reports.load(ReportPeriod.TODAY);

        assertFigures(today, 1, 0, 1, "0.00", 0, "0.00");
        assertFalse(today.hasSales());
        assertEquals(List.of(new SalesPoint("2026-03-15", 0, money("0.00"))), today.timeline());
    }

    @Test
    void cancellingAnOrderAfterAReportChangesTheNextReport() {
        long[] ids = ordersAroundEveryBoundary();
        assertFigures(reports.load(ReportPeriod.LAST_7_DAYS), 4, 3, 1, "76.60", 4, "25.53");

        sales.cancel(ids[2]); // C: 2 mice, 51.00

        assertFigures(reports.load(ReportPeriod.LAST_7_DAYS), 4, 2, 2, "25.60", 2, "12.80");
    }

    @Test
    void ordersWithSeveralLinesCountEveryUnitAndTheirStoredTotal() {
        sales.order("2026-03-15", aigul, laptop.times(1), mouse.times(2), cable.times(3));
        sales.order("2026-03-15", bakyt, mouse.times(1), cable.times(1));

        SalesReport today = reports.load(ReportPeriod.TODAY);

        // 1199.99 + 51.00 + 0.30 = 1251.29, and 25.50 + 0.10 = 25.60
        assertFigures(today, 2, 2, 0, "1276.89", 8, "638.45");
        assertEquals(List.of(
                new TopProduct(cable.id(), "Cable", 4, money("0.40")),
                new TopProduct(mouse.id(), "Mouse", 3, money("76.50")),
                new TopProduct(laptop.id(), "Laptop", 1, money("1199.99"))), today.topProducts());
    }

    @Test
    void theAverageIsRoundedHalfUpToTheCent() throws SQLException {
        SalesData.Item sticker = sales.product("Sticker", "0.01");
        sales.order("2026-03-15", aigul, sticker.times(2));
        sales.order("2026-03-15", bakyt, sticker.times(3));

        // 0.05 / 2 = 0.025: half-up gives 0.03 (half-even would give 0.02).
        assertEquals(money("0.03"), reports.load(ReportPeriod.TODAY).averageOrder());
        assertEquals(money("0.00"), ReportService.average(money("0.00"), 0));
        assertEquals(money("6.67"), ReportService.average(money("20.01"), 3));
    }

    @Test
    void theDailyTimelineHasEveryDayOfThePeriodOldestFirstWithZeroDays() {
        ordersAroundEveryBoundary();

        List<SalesPoint> week = reports.load(ReportPeriod.LAST_7_DAYS).timeline();

        assertEquals(List.of(
                new SalesPoint("2026-03-09", 1, money("51.00")),
                new SalesPoint("2026-03-10", 0, money("0.00")),
                new SalesPoint("2026-03-11", 0, money("0.00")),
                new SalesPoint("2026-03-12", 0, money("0.00")),
                new SalesPoint("2026-03-13", 0, money("0.00")),
                new SalesPoint("2026-03-14", 1, money("25.50")),
                new SalesPoint("2026-03-15", 1, money("0.10"))), week);
    }

    @Test
    void allTimeHasOneTimelinePointPerMonthFromTheFirstSaleToTheLastWithZeroMonths() {
        ordersAroundEveryBoundary();

        List<SalesPoint> months = reports.load(ReportPeriod.ALL_TIME).timeline();

        assertEquals(List.of(
                new SalesPoint("2025-11", 1, money("25.50")),
                new SalesPoint("2025-12", 0, money("0.00")),
                new SalesPoint("2026-01", 0, money("0.00")),
                new SalesPoint("2026-02", 3, money("2502.48")),
                new SalesPoint("2026-03", 6, money("1277.59"))), months);
    }

    @Test
    void theTopListsOfAPeriodRankOnlyItsCompletedOrders() {
        ordersAroundEveryBoundary();

        SalesReport week = reports.load(ReportPeriod.LAST_7_DAYS);

        assertEquals(List.of(
                new TopProduct(mouse.id(), "Mouse", 3, money("76.50")),
                new TopProduct(cable.id(), "Cable", 1, money("0.10"))), week.topProducts());
        assertEquals(List.of(
                new TopCustomer(aigul, "Айгуль Бекова", 2, money("51.10")),
                new TopCustomer(bakyt, "Bakyt Asanov", 1, money("25.50"))), week.topCustomers());
    }

    @Test
    void theBestSellingCategoriesFollowThePeriodAndTheInventoryDoesNot() throws SQLException {
        sales.execute("UPDATE products SET quantity = 0");
        long phones = sales.category("Phones");
        SalesData.Item phone = sales.product("Phone", "500.00", phones, 20, 15);
        SalesData.Item charger = sales.product("Charger", "19.99", sales.category("Chargers"), 10, 2);
        sales.order("2026-03-15", aigul, charger.times(2));
        sales.order("2026-01-10", bakyt, phone.times(6));
        sales.cancelledOrder("2026-03-15", chynara, phone.times(9));

        assertEquals(List.of("Chargers"), categoryNames(ReportPeriod.TODAY));
        assertEquals(List.of("Phones", "Chargers"), categoryNames(ReportPeriod.ALL_TIME));
        for (ReportPeriod period : ReportPeriod.values()) {
            SalesReport report = reports.load(period);
            assertEquals(money("7159.92"), report.inventory().value(), period.label()); // 14 x 500.00 + 8 x 19.99
            assertEquals(22, report.inventory().units(), period.label());
            assertEquals(List.of("Cable", "Laptop", "Mouse", "Phone"),
                    report.inventory().lowStock().stream().map(LowStockItem::productName).toList(), period.label());
        }
    }

    private List<String> categoryNames(ReportPeriod period) {
        return reports.load(period).topCategories().stream().map(TopCategory::name).toList();
    }

    @Test
    void theTopListsHoldAtMostFiveEntries() throws SQLException {
        for (int i = 1; i <= 7; i++) {
            SalesData.Item product = sales.product("Product " + i, i + ".00");
            long customer = sales.customer("Customer " + i);
            sales.order("2026-03-15", customer, product.times(i));
        }

        SalesReport today = reports.load(ReportPeriod.TODAY);

        assertEquals(ReportService.TOP_LIMIT, today.topProducts().size());
        assertEquals(List.of("Product 7", "Product 6", "Product 5", "Product 4", "Product 3"),
                today.topProducts().stream().map(TopProduct::name).toList());
        assertEquals(List.of("Customer 7", "Customer 6", "Customer 5", "Customer 4", "Customer 3"),
                today.topCustomers().stream().map(TopCustomer::name).toList());
        assertEquals(7, today.completedOrders(), "the limit applies to the lists, not to the figures");
    }
}
