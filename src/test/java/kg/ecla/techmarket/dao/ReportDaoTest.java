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
import kg.ecla.techmarket.model.Inventory;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.model.TopCategory;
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
        Database empty = new Database(tempDir.resolve("empty.db")); // no category, product, customer or order
        empty.initSchema();

        ReportDao.Snapshot report = new ReportDao(empty).load(null, null, false, 5);

        assertEquals(new ReportDao.Totals(0, 0, 0, money("0.00"), 0), report.totals());
        assertEquals(List.of(), report.timeline());
        assertEquals(List.of(), report.topProducts());
        assertEquals(List.of(), report.topCategories());
        assertEquals(List.of(), report.topCustomers());
        assertEquals(new Inventory(money("0.00"), 0, List.of()), report.inventory());
    }

    @Test
    void productsWithoutOrdersGiveZerosAndEmptyRankings() {
        ReportDao.Snapshot report = allTime();

        assertEquals(new ReportDao.Totals(0, 0, 0, money("0.00"), 0), report.totals());
        assertEquals(List.of(), report.topProducts());
        assertEquals(List.of(), report.topCategories());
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
        assertEquals(List.of(), report.topCategories());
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
    void categoriesAreRankedByTheUnitsOfAllTheirProductsInCompletedOrdersOnly() throws SQLException {
        long phones = sales.category("Phones");
        long audio = sales.category("Audio");
        sales.category("Monitors"); // has no product
        SalesData.Item phone = sales.product("Phone", "500.00", phones, 100, 5);
        SalesData.Item basicPhone = sales.product("Basic phone", "49.90", phones, 100, 5);
        SalesData.Item headphones = sales.product("Headphones", "80.00", audio, 100, 5);
        sales.order("2026-12-01", aigul, phone.times(2), headphones.times(1), mouse.times(1));
        sales.order("2026-12-02", bakyt, basicPhone.times(3), laptop.times(1));
        sales.cancelledOrder("2026-12-03", aigul, headphones.times(50)); // would make Audio first
        sales.pendingOrder("2026-12-03", bakyt, headphones, 40);         // so would this

        List<TopCategory> top = allTime().topCategories();

        assertEquals(List.of(
                new TopCategory(phones, "Phones", 5, money("1149.70")),              // 2 x 500.00 + 3 x 49.90
                new TopCategory(categoryOf(laptop), "Electronics", 2, money("1225.49")), // 1199.99 + 25.50
                new TopCategory(audio, "Audio", 1, money("80.00"))), top);
    }

    private long categoryOf(SalesData.Item item) throws SQLException {
        return new ProductDao(new Database(tempDir.resolve("reports.db"))).findById(item.id()).orElseThrow().categoryId();
    }

    @Test
    void categoriesWithEqualUnitsAreRankedByRevenueAndOnlyFiveAreListed() throws SQLException {
        for (int i = 1; i <= 6; i++) {
            SalesData.Item item = sales.product("Item " + i, i + ".00", sales.category("Category " + i), 100, 5);
            sales.order("2026-12-01", aigul, item.times(3)); // 3 units each; the revenue is 3 x i
        }

        assertEquals(List.of("Category 6", "Category 5", "Category 4", "Category 3", "Category 2"),
                allTime().topCategories().stream().map(TopCategory::name).toList());
    }

    @Test
    void theCategoryRankingTakesOnlyTheOrdersOfTheRange() throws SQLException {
        SalesData.Item phone = sales.product("Phone", "500.00", sales.category("Phones"), 100, 5);
        sales.order("2026-11-30", aigul, phone.times(9)); // the day before the range
        sales.order("2026-12-01", aigul, phone.times(1));
        sales.order("2026-12-31", bakyt, mouse.times(2));
        sales.order("2027-01-01", bakyt, phone.times(9)); // the end day, not included

        List<TopCategory> december =
                dao.load(LocalDate.parse("2026-12-01"), LocalDate.parse("2027-01-01"), false, 5).topCategories();

        assertEquals(List.of("Electronics", "Phones"), december.stream().map(TopCategory::name).toList());
        assertEquals(List.of(2, 1), december.stream().map(TopCategory::units).toList());
    }

    @Test
    void theUnitsOfAProductCountForTheCategoryItHasNow() throws SQLException {
        long gaming = sales.category("Gaming");
        sales.order("2026-12-01", aigul, mouse.times(4));

        sales.execute("UPDATE products SET category_id = ? WHERE id = ?", gaming, mouse.id());

        assertEquals(List.of(new TopCategory(gaming, "Gaming", 4, money("102.00"))), allTime().topCategories());
    }

    @Test
    void theInventoryValueAddsUpPriceTimesQuantityOfEveryProduct() throws SQLException {
        long parts = sales.category("Parts");
        sales.execute("UPDATE products SET quantity = 0"); // the three products of setUp add nothing
        assertEquals(money("0.00"), allTime().inventory().value(), "a store whose products are all sold out");
        assertEquals(0, allTime().inventory().units());

        sales.product("Adapter", "1.15", parts, 3, 5);       // 3.45; as a double, 1.15 * 100 is just below 115
        sales.product("Screw", "0.10", parts, 7, 5);         // 0.70
        sales.product("Server", "2499.99", parts, 12, 5);    // 29999.88
        sales.product("Sold out", "999.00", parts, 0, 5);    // nothing
        sales.product("Gift", "0.00", parts, 40, 5);         // free, but in stock

        Inventory inventory = allTime().inventory();
        assertEquals(money("30004.03"), inventory.value());
        assertEquals(62, inventory.units());
    }

    @Test
    void theLargestPriceAndQuantityOfTheProductFormAreAddedUpExactly() throws SQLException {
        sales.execute("UPDATE products SET quantity = 0");
        long servers = sales.category("Servers");
        sales.product("Server A", "1000000.00", servers, 1_000_000, 5);
        sales.product("Server B", "999999.99", servers, 1_000_000, 5);

        assertEquals(money("1999999990000.00"), allTime().inventory().value());
    }

    @Test
    void theInventoryFollowsOrdersAndCancellationsButNotTheDateRange() throws SQLException {
        sales.execute("UPDATE products SET quantity = 10");
        assertEquals(money("12255.90"), allTime().inventory().value()); // 10 x (1199.99 + 25.50 + 0.10)

        long order = sales.order("2026-12-01", aigul, laptop.times(2));
        assertEquals(money("9855.92"), allTime().inventory().value());
        assertEquals(28, allTime().inventory().units());
        ReportDao.Snapshot noOrders = dao.load(LocalDate.parse("2020-01-01"), LocalDate.parse("2020-01-02"), false, 5);
        assertEquals(allTime().inventory(), noOrders.inventory());

        sales.cancel(order);
        assertEquals(money("12255.90"), allTime().inventory().value());
    }

    @Test
    void theLowStockListHasEveryProductAtOrBelowItsMinimumSmallestStockFirst() throws SQLException {
        long parts = sales.category("Parts");
        sales.product("Above", "1.00", parts, 6, 5);
        SalesData.Item at = sales.product("At the minimum", "1.00", parts, 5, 5);
        SalesData.Item below = sales.product("Below", "1.00", parts, 4, 20);
        SalesData.Item soldOut = sales.product("Sold out", "1.00", parts, 0, 5);
        SalesData.Item noMinimum = sales.product("No minimum, sold out", "1.00", parts, 0, 0);
        sales.product("No minimum, one left", "1.00", parts, 1, 0);

        List<LowStockItem> low = allTime().inventory().lowStock();

        assertEquals(List.of(
                new LowStockItem(noMinimum.id(), "No minimum, sold out", "Parts", 0, 0),
                new LowStockItem(soldOut.id(), "Sold out", "Parts", 0, 5),
                new LowStockItem(below.id(), "Below", "Parts", 4, 20),
                new LowStockItem(at.id(), "At the minimum", "Parts", 5, 5)), low);
        assertEquals(List.of(StockStatus.OUT_OF_STOCK, StockStatus.OUT_OF_STOCK, StockStatus.LOW_STOCK,
                StockStatus.LOW_STOCK), low.stream().map(LowStockItem::status).toList());
    }

    @Test
    void theLowStockListIsNotCutOffLikeTheRankings() throws SQLException {
        long parts = sales.category("Parts");
        for (int i = 0; i < 40; i++) {
            sales.product("Part " + i, "1.00", parts, i % 5, 5);
        }

        assertEquals(40, allTime().inventory().lowStock().size());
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
