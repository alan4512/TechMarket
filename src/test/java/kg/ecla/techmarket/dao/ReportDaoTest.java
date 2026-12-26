package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;

/** The report queries on a real temporary SQLite file: what they add up, what they leave out, and how they rank. */
class ReportDaoTest {

    @TempDir Path tempDir;
    private ReportDao dao;
    private SalesData sales;
    private SalesData.Item laptop;
    private SalesData.Item mouse;
    private SalesData.Item cable;
    private long aigul;
    private long bakyt;

    @BeforeEach
    void setUp() throws SQLException {
        Database database = new Database(tempDir.resolve("reports.db"));
        database.initSchema();
        dao = new ReportDao(database);
        sales = new SalesData(database);
        laptop = sales.product("Laptop", "1199.99");
        mouse = sales.product("Mouse", "25.50");
        cable = sales.product("Cable", "0.10");
        aigul = sales.customer("Айгуль Бекова");
        bakyt = sales.customer("Bakyt Asanov");
    }

    private ReportDao.Snapshot allTime() {
        return dao.load(null, null, false, 5);
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    @Test
    void anEmptyDatabaseGivesZerosAndEmptyListsWithoutAnError() {
        ReportDao.Snapshot report = allTime();

        assertEquals(new ReportDao.Totals(0, 0, 0, money("0.00"), 0), report.totals());
        assertEquals(List.of(), report.timeline());
        assertEquals(List.of(), report.topProducts());
        assertEquals(List.of(), report.topCustomers());
    }

    @Test
    void completedOrdersAreAddedUpExactlyToTheCent() {
        // 0.10 stored as REAL is not exact; 3 x 0.10 summed as doubles would be 0.30000000000000004.
        sales.order("2026-12-01", aigul, cable.times(1));
        sales.order("2026-12-01", aigul, cable.times(1));
        sales.order("2026-12-02", bakyt, cable.times(1));
        sales.order("2026-12-03", bakyt, laptop.times(1), mouse.times(2));

        ReportDao.Totals totals = allTime().totals();

        assertEquals(4, totals.totalOrders());
        assertEquals(4, totals.completedOrders());
        assertEquals(0, totals.cancelledOrders());
        assertEquals(money("1251.29"), totals.revenue()); // 0.30 + 1199.99 + 51.00
        assertEquals(6, totals.unitsSold());
    }

    @Test
    void anAmountWhoseDoubleIsJustBelowTheCentIsRoundedNotCutOff() throws SQLException {
        // As a double, 1.15 * 100 is 114.99999999999999; cutting it off would report 1.14.
        SalesData.Item adapter = sales.product("Adapter", "1.15");
        sales.order("2026-12-01", aigul, adapter.times(1));

        ReportDao.Snapshot report = allTime();

        assertEquals(money("1.15"), report.totals().revenue());
        assertEquals(money("1.15"), report.timeline().get(0).revenue());
        assertEquals(money("1.15"), report.topProducts().get(0).revenue());
        assertEquals(money("1.15"), report.topCustomers().get(0).spent());
    }

    @Test
    void aCancelledOrderIsCountedAsCancelledButInNoSalesFigure() {
        sales.order("2026-12-01", aigul, mouse.times(2));
        sales.cancelledOrder("2026-12-01", bakyt, laptop.times(3));

        ReportDao.Snapshot report = allTime();

        assertEquals(new ReportDao.Totals(2, 1, 1, money("51.00"), 2), report.totals());
        assertEquals(List.of(new SalesPoint("2026-12-01", 1, money("51.00"))), report.timeline());
        assertEquals(List.of(new TopProduct(mouse.id(), "Mouse", 2, money("51.00"))), report.topProducts());
        assertEquals(List.of(new TopCustomer(aigul, "Айгуль Бекова", 1, money("51.00"))), report.topCustomers());
    }

    @Test
    void onlyCancelledOrdersGiveCountsAndNoSales() {
        sales.cancelledOrder("2026-12-01", aigul, laptop.times(1));
        sales.cancelledOrder("2026-12-02", bakyt, mouse.times(1));

        ReportDao.Snapshot report = allTime();

        assertEquals(new ReportDao.Totals(2, 0, 2, money("0.00"), 0), report.totals());
        assertEquals(List.of(), report.timeline());
        assertEquals(List.of(), report.topProducts());
        assertEquals(List.of(), report.topCustomers());
    }

    @Test
    void aPendingOrderIsInTheTotalCountButNeitherCompletedNorCancelledNorSold() throws SQLException {
        sales.order("2026-12-01", aigul, mouse.times(1));
        sales.pendingOrder("2026-12-01", bakyt, laptop, 2);

        ReportDao.Snapshot report = allTime();

        assertEquals(new ReportDao.Totals(2, 1, 0, money("25.50"), 1), report.totals());
        assertEquals(List.of(mouse.id()), report.topProducts().stream().map(TopProduct::productId).toList());
        assertEquals(List.of(aigul), report.topCustomers().stream().map(TopCustomer::customerId).toList());
    }

    @Test
    void theRangeIncludesItsFirstDayAndExcludesItsEndDay() {
        sales.order("2026-12-19", aigul, cable.times(1));   // the day before: out
        sales.order("2026-12-20", aigul, cable.times(2));   // first day: in
        sales.order("2026-12-26", bakyt, cable.times(4));   // last day: in
        sales.order("2026-12-27", bakyt, cable.times(8));   // the end day: out

        ReportDao.Snapshot report = dao.load(LocalDate.parse("2026-12-20"), LocalDate.parse("2026-12-27"), false, 5);

        assertEquals(new ReportDao.Totals(2, 2, 0, money("0.60"), 6), report.totals());
        assertEquals(List.of(new SalesPoint("2026-12-20", 1, money("0.20")),
                new SalesPoint("2026-12-26", 1, money("0.40"))), report.timeline());
        assertEquals(List.of(new TopProduct(cable.id(), "Cable", 6, money("0.60"))), report.topProducts());
    }

    @Test
    void ordersOutsideTheRangeAreLeftOutOfEveryFigureIncludingTheCounts() {
        sales.cancelledOrder("2026-11-30", aigul, laptop.times(1));
        sales.order("2026-11-30", aigul, laptop.times(1));
        sales.order("2027-01-01", bakyt, laptop.times(1));

        ReportDao.Snapshot december = dao.load(LocalDate.parse("2026-12-01"), LocalDate.parse("2027-01-01"), false, 5);

        assertEquals(new ReportDao.Totals(0, 0, 0, money("0.00"), 0), december.totals());
        assertEquals(List.of(), december.timeline());
        assertEquals(List.of(), december.topProducts());
        assertEquals(List.of(), december.topCustomers());
    }

    @Test
    void anOpenRangeOnOneSideOnlyLimitsThatSide() {
        sales.order("2026-11-30", aigul, cable.times(1));
        sales.order("2026-12-15", aigul, cable.times(2));

        assertEquals(2, dao.load(LocalDate.parse("2026-12-01"), null, false, 5).totals().unitsSold());
        assertEquals(1, dao.load(null, LocalDate.parse("2026-12-01"), false, 5).totals().unitsSold());
    }

    @Test
    void theTimelineGroupsCompletedOrdersByDayOrByMonth() {
        sales.order("2026-11-30", aigul, mouse.times(1));
        sales.order("2026-12-05", aigul, mouse.times(1));
        sales.order("2026-12-05", bakyt, laptop.times(1));
        sales.cancelledOrder("2026-12-05", bakyt, laptop.times(1));
        sales.order("2026-12-24", bakyt, cable.times(3));

        assertEquals(List.of(
                new SalesPoint("2026-11-30", 1, money("25.50")),
                new SalesPoint("2026-12-05", 2, money("1225.49")),
                new SalesPoint("2026-12-24", 1, money("0.30"))), dao.load(null, null, false, 5).timeline());
        assertEquals(List.of(
                new SalesPoint("2026-11", 1, money("25.50")),
                new SalesPoint("2026-12", 3, money("1225.79"))), dao.load(null, null, true, 5).timeline());
    }

    @Test
    void productsAreRankedByUnitsAcrossOrdersAndLinesThenByRevenueAndAtMostFive() throws SQLException {
        SalesData.Item phone = sales.product("Phone", "500.00");
        SalesData.Item case1 = sales.product("Case", "15.00");
        SalesData.Item charger = sales.product("Charger", "19.99");
        // Mouse: 2 + 3 = 5 units in two orders; Cable: 5 units in one line, less revenue than Mouse.
        sales.order("2026-12-01", aigul, mouse.times(2), cable.times(5), phone.times(1));
        sales.order("2026-12-02", bakyt, mouse.times(3), case1.times(4), charger.times(2));
        sales.order("2026-12-03", bakyt, laptop.times(1), case1.times(1));
        sales.cancelledOrder("2026-12-03", aigul, charger.times(50)); // would make Charger first

        // Mouse, Case and Cable all sold 5 units: the higher revenue ranks first. Laptop and Phone sold 1 each.
        List<TopProduct> top = allTime().topProducts();

        assertEquals(List.of(
                new TopProduct(mouse.id(), "Mouse", 5, money("127.50")),
                new TopProduct(case1.id(), "Case", 5, money("75.00")),
                new TopProduct(cable.id(), "Cable", 5, money("0.50")),
                new TopProduct(charger.id(), "Charger", 2, money("39.98")),
                new TopProduct(laptop.id(), "Laptop", 1, money("1199.99"))),
                top, "Phone, sixth with less revenue than Laptop, is left out");
    }

    @Test
    void customersAreRankedBySpendingOnCompletedOrdersAndAtMostFive() throws SQLException {
        long c3 = sales.customer("Chynara");
        long c4 = sales.customer("Dastan");
        long c5 = sales.customer("Elnura");
        long c6 = sales.customer("Farid");
        sales.order("2026-12-01", aigul, mouse.times(1));                  // 25.50
        sales.order("2026-12-02", aigul, mouse.times(1));                  // + 25.50 = 51.00, 2 orders
        sales.order("2026-12-01", bakyt, laptop.times(1));                 // 1199.99
        sales.order("2026-12-01", c3, cable.times(1));                     // 0.10, sixth: left out
        sales.order("2026-12-01", c4, mouse.times(3));                     // 76.50
        sales.order("2026-12-01", c5, mouse.times(2));                     // 51.00, 1 order
        sales.order("2026-12-01", c6, cable.times(10));                    // 1.00
        sales.cancelledOrder("2026-12-01", c3, laptop.times(5));           // would make Chynara first

        List<TopCustomer> top = allTime().topCustomers();

        assertEquals(List.of(
                new TopCustomer(bakyt, "Bakyt Asanov", 1, money("1199.99")),
                new TopCustomer(c4, "Dastan", 1, money("76.50")),
                new TopCustomer(aigul, "Айгуль Бекова", 2, money("51.00")), // equal spending: more orders first
                new TopCustomer(c5, "Elnura", 1, money("51.00")),
                new TopCustomer(c6, "Farid", 1, money("1.00"))), top);
    }

    @Test
    void theLimitIsBoundAsAParameter() {
        sales.order("2026-12-01", aigul, mouse.times(1), cable.times(2), laptop.times(3));

        ReportDao.Snapshot report = dao.load(null, null, false, 2);

        assertEquals(List.of("Laptop", "Cable"), report.topProducts().stream().map(TopProduct::name).toList());
        assertEquals(1, report.topCustomers().size());
    }

    @Test
    void theReadLockIsReleasedAndALaterOrderIsSeenByTheNextLoad() {
        sales.order("2026-12-01", aigul, mouse.times(1));
        assertEquals(1, allTime().totals().completedOrders());

        // If load() had left its read transaction open, this write would wait and fail with SQLITE_BUSY.
        long second = sales.order("2026-12-01", bakyt, mouse.times(1));
        assertEquals(2, allTime().totals().completedOrders());

        sales.cancel(second);
        ReportDao.Totals totals = allTime().totals();
        assertEquals(1, totals.completedOrders());
        assertEquals(1, totals.cancelledOrders());
    }

    @Test
    void aDatabaseErrorBecomesADataAccessException() throws SQLException {
        sales.execute("DROP TABLE order_items");

        DataAccessException e = assertThrows(DataAccessException.class, this::allTime);

        assertEquals("Cannot load the sales report", e.getMessage());
        assertTrue(e.getCause() instanceof SQLException);
    }
}
