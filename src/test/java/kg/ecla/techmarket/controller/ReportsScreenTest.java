package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.LongStream;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.ReportDao;
import kg.ecla.techmarket.dao.SalesData;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.SalesReport;
import kg.ecla.techmarket.model.TopCategory;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.ReportService;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Reports page (FXML + controller + service + DAO + SQLite) on the JavaFX thread. "Today" is fixed
 * at 2026-03-15 by giving the page a service with a fixed clock. No window is shown.
 */
class ReportsScreenTest {

    private static final LocalDate TODAY = LocalDate.parse("2026-03-15");

    @TempDir Path tempDir;
    private Database database;
    private SalesData sales;
    private Parent content;
    private ReportsController controller;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database(tempDir.resolve("reports.db"));
        AppContext.initialize(database);
        sales = new SalesData(database);
    }

    private ReportService fixedService() {
        return new ReportService(new ReportDao(database),
                Clock.fixed(Instant.parse(TODAY + "T12:00:00Z"), ZoneOffset.UTC));
    }

    /** Loads the page and gives it the fixed-clock service before any result can arrive on the JavaFX thread. */
    private void openPage(ReportService service) throws Exception {
        FXMLLoader loader = Navigator.loader("reports.fxml");
        runFx(() -> {
            ScrollPane page = (ScrollPane) Navigator.load(loader);
            controller = loader.getController();
            controller.useService(service); // the load started by initialize() is now outdated and dropped
            new Scene(page, 1240, 1400);
            page.applyCss(); // the ScrollPane skin puts the content into the scene, so its tables can lay out cells
            page.layout();
            content = (Parent) page.getContent();
        });
    }

    private SalesReport awaitReport(Predicate<SalesReport> ready) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            SalesReport shown = onFx(controller::shown);
            if (shown != null && ready.test(shown)) {
                return shown;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("The page did not show the expected report");
    }

    private SalesReport awaitPeriod(ReportPeriod period) throws Exception {
        return awaitReport(r -> r.period() == period);
    }

    private void choose(ReportPeriod period) throws Exception {
        runFx(() -> periodFilter().setValue(period));
    }

    @SuppressWarnings("unchecked")
    private ComboBox<ReportPeriod> periodFilter() {
        return (ComboBox<ReportPeriod>) content.lookup("#periodFilter");
    }

    private String text(String id) throws Exception {
        return onFx(() -> ((Label) content.lookup("#" + id)).getText());
    }

    private boolean visible(String id) throws Exception {
        return onFx(() -> content.lookup("#" + id).isVisible());
    }

    private List<String> cards() throws Exception {
        List<String> values = new ArrayList<>();
        for (String id : List.of("totalOrdersValue", "completedOrdersValue", "cancelledOrdersValue",
                "revenueValue", "unitsSoldValue", "averageOrderValue")) {
            values.add(text(id));
        }
        return values;
    }

    @SuppressWarnings("unchecked")
    private List<String> chartLabels(String id) throws Exception {
        return onFx(() -> {
            XYChart<String, Number> chart = (XYChart<String, Number>) content.lookup("#" + id);
            return chart.getData().get(0).getData().stream().map(XYChart.Data::getXValue).toList();
        });
    }

    @SuppressWarnings("unchecked")
    private List<Double> chartValues(String id) throws Exception {
        return onFx(() -> {
            XYChart<String, Number> chart = (XYChart<String, Number>) content.lookup("#" + id);
            return chart.getData().get(0).getData().stream().map(d -> d.getYValue().doubleValue()).toList();
        });
    }

    @SuppressWarnings("unchecked")
    private <T> List<T> rows(String tableId) throws Exception {
        return onFx(() -> List.copyOf(((TableView<T>) content.lookup("#" + tableId)).getItems()));
    }

    /** The texts of one column's filled cells, top to bottom; cells only exist after CSS and layout. */
    private List<String> columnTexts(String tableId, int column) throws Exception {
        return onFx(() -> {
            TableView<?> table = (TableView<?>) content.lookup("#" + tableId);
            table.applyCss();
            table.layout();
            List<String> texts = new ArrayList<>();
            for (Node node : table.lookupAll(".table-cell")) {
                if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() == table.getColumns().get(column)
                        && cell.getTableRow() != null && cell.getTableRow().getItem() != null) {
                    texts.add(cell.getIndex() + ":" + cell.getText());
                }
            }
            texts.sort(null);
            return texts;
        });
    }

    private void someSales() throws SQLException {
        long aigul = sales.customer("Айгуль Бекова");
        long bakyt = sales.customer("Bakyt Asanov");
        SalesData.Item laptop = sales.product("Laptop", "1199.99");
        SalesData.Item mouse = sales.product("Mouse", "25.50");
        sales.order("2026-03-15", aigul, mouse.times(2));                 // today
        sales.order("2026-03-12", bakyt, laptop.times(1), mouse.times(1)); // this week
        sales.order("2026-01-20", aigul, laptop.times(1));                // all time only
        sales.cancelledOrder("2026-03-15", bakyt, laptop.times(4));       // cancelled today
    }

    @Test
    void anEmptyDatabaseShowsZerosAndEmptyStatesInsteadOfCharts() throws Exception {
        openPage(fixedService());

        SalesReport report = awaitPeriod(ReportPeriod.LAST_30_DAYS);

        assertFalse(report.hasSales());
        assertEquals(List.of("0", "0", "0", "$0.00", "0", "$0.00"), cards());
        assertEquals("Feb 14, 2026 – Mar 15, 2026", text("rangeLabel"));
        assertFalse(visible("revenueChart"));
        assertFalse(visible("ordersChart"));
        assertTrue(visible("revenueChartEmpty"));
        assertEquals("No completed orders in this period.", text("revenueChartEmpty"));
        assertTrue(visible("ordersChartEmpty"));
        assertEquals(List.of(), rows("productTable"));
        assertEquals(List.of(), rows("customerTable"));
        assertEquals(List.of(), rows("categoryTable"));
        assertEquals(List.of("$0.00", "0", "0"), inventoryCards());
        assertEquals(List.of(), rows("lowStockTable"));
        assertEquals("No product is at or below its minimum stock.", text("lowStockEmpty"));
        assertFalse(visible("errorLabel"));
    }

    private List<String> inventoryCards() throws Exception {
        return List.of(text("inventoryValue"), text("stockUnitsValue"), text("lowStockValue"));
    }

    @Test
    void theCategoryTableAndTheInventoryShowTheDatabase() throws Exception {
        long phones = sales.category("Phones");
        SalesData.Item phone = sales.product("Phone", "500.00", phones, 20, 15);
        SalesData.Item cable = sales.product("Cable", "4.50", sales.category("Cables"), 9, 2);
        sales.product("Headset", "80.00", phones, 0, 5);
        long aigul = sales.customer("Айгуль Бекова");
        sales.order("2026-03-15", aigul, phone.times(1), cable.times(3));
        sales.order("2026-01-20", aigul, phone.times(5));
        sales.cancelledOrder("2026-03-15", aigul, phone.times(8));
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        assertEquals(List.of("0:1", "1:2"), columnTexts("categoryTable", 0), "rank");
        assertEquals(List.of("0:Cables", "1:Phones"), columnTexts("categoryTable", 1), "category");
        assertEquals(List.of("0:3", "1:1"), columnTexts("categoryTable", 2), "units");
        assertEquals(List.of("0:$13.50", "1:$500.00"), columnTexts("categoryTable", 3), "revenue");
        assertEquals(List.of("$7,027.00", "20", "2"), inventoryCards()); // 14 x 500.00 + 6 x 4.50; two low
        assertEquals(List.of("0:Headset", "1:Phone"), columnTexts("lowStockTable", 0));
        assertEquals(List.of("Cables", "Phones"), nameTooltips("categoryTable"), "a cut-off name can still be read");
        assertEquals(List.of("0:Phones", "1:Phones"), columnTexts("lowStockTable", 1));
        assertEquals(List.of("0:0", "1:14"), columnTexts("lowStockTable", 2), "in stock");
        assertEquals(List.of("0:5", "1:15"), columnTexts("lowStockTable", 3), "minimum");
        assertEquals(List.of("Low stock badge-warn", "Out of stock badge-danger"), lowStockBadges());

        choose(ReportPeriod.ALL_TIME);
        awaitPeriod(ReportPeriod.ALL_TIME);
        List<TopCategory> allTime = rows("categoryTable");
        assertEquals(List.of("Phones", "Cables"), allTime.stream().map(TopCategory::name).toList());
        assertEquals(List.of("$7,027.00", "20", "2"), inventoryCards(), "the inventory does not follow the period");
    }

    /** The tooltips of all cells of the table that have one, sorted. */
    private List<String> nameTooltips(String tableId) throws Exception {
        return onFx(() -> content.lookup("#" + tableId).lookupAll(".table-cell").stream()
                .map(n -> ((TableCell<?, ?>) n).getTooltip()).filter(t -> t != null).map(t -> t.getText()).sorted().toList());
    }

    /** The texts and colours of the badges in the low-stock table, sorted. */
    private List<String> lowStockBadges() throws Exception {
        return onFx(() -> content.lookup("#lowStockTable").lookupAll(".badge").stream()
                .map(n -> ((Label) n).getText() + " " + n.getStyleClass().get(n.getStyleClass().size() - 1))
                .sorted().toList());
    }

    @Test
    void everyRowOfTheRankingsIsVisibleWithoutScrollingInTheTable() throws Exception {
        for (int i = 1; i <= 6; i++) {
            SalesData.Item item = sales.product("Product " + i, "10.00", sales.category("Category " + i), 100, 5);
            sales.order("2026-03-15", sales.customer("Customer " + i), item.times(i));
        }
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        for (String table : List.of("productTable", "customerTable", "categoryTable")) {
            assertEquals(5, fullyVisibleRows(table), table);
        }
    }

    @Test
    void theLowStockTableGrowsToTenRowsAndThenSaysHowManyThereAre() throws Exception {
        long parts = sales.category("Parts");
        for (int i = 1; i <= 10; i++) {
            sales.product("Part " + i, "1.00", parts, 1, 5);
        }
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);
        assertEquals(10, fullyVisibleRows("lowStockTable"));
        assertEquals("All products at or below their minimum stock", text("lowStockCaption"));

        sales.product("Part 11", "1.00", parts, 1, 5);
        choose(ReportPeriod.TODAY);
        awaitPeriod(ReportPeriod.TODAY);
        assertEquals(10, fullyVisibleRows("lowStockTable"));
        List<LowStockItem> all = rows("lowStockTable");
        assertEquals(11, all.size());
        assertEquals("11", text("lowStockValue"));
        assertEquals("All products at or below their minimum stock; scroll inside the table to see all 11",
                text("lowStockCaption"));
    }

    /** How many filled rows lie completely inside the table, with the styles of the app. */
    private int fullyVisibleRows(String tableId) throws Exception {
        return onFx(() -> {
            Scene scene = content.getScene();
            if (scene.getStylesheets().isEmpty()) {
                scene.getStylesheets().add(Navigator.stylesheet());
            }
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            TableView<?> table = (TableView<?>) content.lookup("#" + tableId);
            int visible = 0;
            for (Node node : table.lookupAll(".table-row-cell")) {
                if (node instanceof TableRow<?> row && !row.isEmpty() && row.isVisible()
                        && table.sceneToLocal(row.localToScene(row.getLayoutBounds())).getMaxY() <= table.getHeight()) {
                    visible++;
                }
            }
            return visible;
        });
    }

    @Test
    void theCardsShowTheSelectedPeriodAndChangeWithTheFilter() throws Exception {
        someSales();
        openPage(fixedService());

        awaitPeriod(ReportPeriod.LAST_30_DAYS);
        // 51.00 + (1199.99 + 25.50) = 1276.49 over 2 completed orders; the cancelled 4 laptops are not sold.
        assertEquals(List.of("3", "2", "1", "$1,276.49", "4", "$638.25"), cards());

        choose(ReportPeriod.TODAY);
        awaitPeriod(ReportPeriod.TODAY);
        assertEquals(List.of("2", "1", "1", "$51.00", "2", "$51.00"), cards());
        assertEquals("Mar 15, 2026", text("rangeLabel"));

        choose(ReportPeriod.ALL_TIME);
        awaitPeriod(ReportPeriod.ALL_TIME);
        assertEquals(List.of("4", "3", "1", "$2,476.48", "5", "$825.49"), cards());
        assertEquals("All orders", text("rangeLabel"));
    }

    @Test
    void theChartsShowEveryDayOfThePeriodOrEveryMonthOfAllTime() throws Exception {
        someSales();
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        choose(ReportPeriod.LAST_7_DAYS);
        awaitPeriod(ReportPeriod.LAST_7_DAYS);
        assertTrue(visible("revenueChart"));
        assertFalse(visible("revenueChartEmpty"));
        assertEquals(List.of("Mar 9", "Mar 10", "Mar 11", "Mar 12", "Mar 13", "Mar 14", "Mar 15"),
                chartLabels("revenueChart"));
        assertEquals(List.of(0.0, 0.0, 0.0, 1225.49, 0.0, 0.0, 51.0), chartValues("revenueChart"));
        assertEquals(List.of(0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 1.0), chartValues("ordersChart"));
        assertEquals("Revenue of completed orders per day", text("revenueChartCaption"));

        choose(ReportPeriod.ALL_TIME);
        awaitPeriod(ReportPeriod.ALL_TIME);
        assertEquals(List.of("Jan 2026", "Feb 2026", "Mar 2026"), chartLabels("ordersChart"));
        assertEquals(List.of(1.0, 0.0, 2.0), chartValues("ordersChart"));
        assertEquals("Completed orders per month", text("ordersChartCaption"));
    }

    @Test
    void theBarsAndPointsOfTheChartsTellTheirExactValue() throws Exception {
        someSales();
        openPage(fixedService());
        choose(ReportPeriod.ALL_TIME);
        awaitPeriod(ReportPeriod.ALL_TIME);
        assertEquals("1 order\nJan 2026", chartTooltips("ordersChart").get(0));
        assertEquals("2 orders\nMar 2026", chartTooltips("ordersChart").get(2));
        assertEquals("$0.00\nFeb 2026", chartTooltips("revenueChart").get(1));
    }

    /** The texts shown while the mouse is over a value; Tooltip.install keeps the tooltip in the node's properties. */
    @SuppressWarnings("unchecked")
    private List<String> chartTooltips(String id) throws Exception {
        return onFx(() -> {
            XYChart<String, Number> chart = (XYChart<String, Number>) content.lookup("#" + id);
            return chart.getData().get(0).getData().stream()
                    .map(value -> ((Tooltip) value.getNode().getProperties().get("javafx.scene.control.Tooltip")).getText())
                    .toList();
        });
    }

    @Test
    void threeMonthsAreThinBarsAndThirtyDaysStayApart() throws Exception {
        someSales();
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);
        List<Double> days = barWidths();
        assertEquals(30, days.size());
        assertTrue(days.stream().allMatch(width -> width > 2 && width < 24), "days: " + days);

        choose(ReportPeriod.ALL_TIME);
        awaitPeriod(ReportPeriod.ALL_TIME);
        List<Double> months = barWidths();
        assertEquals(3, months.size());
        assertTrue(months.stream().allMatch(width -> Math.abs(width - 24) <= 1), "months: " + months);
    }

    @SuppressWarnings("unchecked")
    private List<Double> barWidths() throws Exception {
        for (int i = 0; i < 3; i++) { // the gap between the bars follows from the first layout
            runFx(() -> {
                content.getScene().getRoot().applyCss();
                content.getScene().getRoot().layout();
            });
        }
        return onFx(() -> {
            XYChart<String, Number> chart = (XYChart<String, Number>) content.lookup("#revenueChart");
            return chart.getData().get(0).getData().stream()
                    .map(value -> value.getNode().getLayoutBounds().getWidth()).toList();
        });
    }

    @Test
    void theAxisOfTheOrdersHasOnlyWholeNumbers() throws Exception {
        assertEquals(List.of("0 to 1 by 1", "0 to 4 by 1", "0 to 6 by 1", "0 to 8 by 2", "0 to 30 by 5", "0 to 150 by 50"),
                onFx(() -> LongStream.of(0, 3, 5, 6, 28, 140).mapToObj(highest -> {
                    NumberAxis axis = new NumberAxis();
                    ReportsController.wholeNumbers(axis, highest);
                    return Math.round(axis.getLowerBound()) + " to " + Math.round(axis.getUpperBound())
                            + " by " + Math.round(axis.getTickUnit());
                }).toList()));
    }

    @Test
    void theTopTablesRankProductsAndCustomersOfCompletedOrders() throws Exception {
        someSales();
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        List<TopProduct> products = rows("productTable");
        assertEquals(List.of("Mouse", "Laptop"), products.stream().map(TopProduct::name).toList());
        assertEquals(List.of("0:1", "1:2"), columnTexts("productTable", 0), "rank");
        assertEquals(List.of("0:3", "1:1"), columnTexts("productTable", 2), "units");
        assertEquals(List.of("0:$76.50", "1:$1,199.99"), columnTexts("productTable", 3), "revenue");

        List<TopCustomer> customers = rows("customerTable");
        assertEquals(List.of("Bakyt Asanov", "Айгуль Бекова"), customers.stream().map(TopCustomer::name).toList());
        assertEquals(List.of("0:Bakyt Asanov", "1:Айгуль Бекова"), columnTexts("customerTable", 1));
        assertEquals(List.of("0:$1,225.49", "1:$51.00"), columnTexts("customerTable", 3), "spent");
    }

    @Test
    void aDatabaseErrorIsShownAndNoFigureOfTheEarlierPeriodStays() throws Exception {
        someSales();
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        sales.execute("DROP TABLE order_items");
        choose(ReportPeriod.TODAY);

        long deadline = System.currentTimeMillis() + 10_000;
        while (!visible("errorLabel") && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertTrue(visible("errorLabel"), "the error is shown");
        assertEquals("Could not load the report: Cannot load the sales report. "
                + "Open the page again or choose another period to retry.", text("errorLabel"));
        assertEquals(List.of("—", "—", "—", "—", "—", "—"), cards());
        assertEquals(List.of("—", "—", "—"), inventoryCards());
        assertEquals(List.of(), rows("categoryTable"));
        assertEquals(List.of(), rows("lowStockTable"));
        assertEquals("The report could not be loaded.", text("lowStockEmpty"));
        assertFalse(visible("revenueChart"));
        assertEquals("The report could not be loaded.", text("revenueChartEmpty"));
        assertEquals(List.of(), rows("productTable"));
        assertEquals(List.of(), rows("customerTable"));
        assertNull(onFx(controller::shown));
    }

    @Test
    void aSlowEarlierLoadThatFinishesLastDoesNotReplaceTheNewerPeriod() throws Exception {
        someSales();
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch slowDone = new CountDownLatch(1);
        ReportService slowForThirtyDays = new ReportService(new ReportDao(database),
                Clock.fixed(Instant.parse(TODAY + "T12:00:00Z"), ZoneOffset.UTC)) {
            @Override
            public SalesReport load(ReportPeriod period) {
                SalesReport report = super.load(period);
                if (period == ReportPeriod.LAST_30_DAYS) {
                    try {
                        release.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    slowDone.countDown();
                }
                return report;
            }
        };
        openPage(slowForThirtyDays); // the Last 30 days load waits

        choose(ReportPeriod.TODAY);
        awaitPeriod(ReportPeriod.TODAY);
        release.countDown();
        assertTrue(slowDone.await(10, TimeUnit.SECONDS));
        Thread.sleep(300); // time for the old result to reach the JavaFX thread
        onFx(() -> null);

        assertEquals(ReportPeriod.TODAY, onFx(controller::shown).period());
        assertEquals(List.of("2", "1", "1", "$51.00", "2", "$51.00"), cards());
    }

    @Test
    void theFilterOffersTheFivePeriodsAndStartsWithTheLast30Days() throws Exception {
        openPage(fixedService());
        awaitPeriod(ReportPeriod.LAST_30_DAYS);

        assertEquals(List.of("Today", "Last 7 days", "Last 30 days", "This month", "All time"),
                onFx(() -> periodFilter().getItems().stream().map(ReportPeriod::label).toList()));
        assertEquals(ReportPeriod.LAST_30_DAYS, onFx(() -> periodFilter().getValue()));
    }
}
