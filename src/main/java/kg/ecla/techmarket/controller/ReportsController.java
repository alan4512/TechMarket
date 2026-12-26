package kg.ecla.techmarket.controller;

import java.util.List;
import java.util.function.Function;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.Axis;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.StringConverter;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Inventory;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.SalesReport;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.model.TopCategory;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.ReportService;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Charts;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.TableCells;

/**
 * Reports page: summary cards, two charts over time and the top products, customers and categories for a date
 * filter. Below them, whatever the filter: the current inventory value and every low-stock product.
 * The report is read on a worker thread each time the page opens and each time the filter changes.
 */
public class ReportsController {

    private static final String NO_VALUE = "—";
    /** The low-stock table is as high as its rows, between these two; more rows than that are scrolled to. */
    private static final int MIN_LOW_STOCK_ROWS = 3;
    private static final int MAX_LOW_STOCK_ROWS = 10;
    /** The heights that app.css gives a table: the header with 2 pixels to spare, and one row with its borders. */
    private static final double HEADER_HEIGHT = 42;
    private static final double ROW_HEIGHT = 44;

    @FXML private ComboBox<ReportPeriod> periodFilter;
    @FXML private Label rangeLabel;
    @FXML private Label errorLabel;
    @FXML private Label totalOrdersValue;
    @FXML private Label completedOrdersValue;
    @FXML private Label cancelledOrdersValue;
    @FXML private Label revenueValue;
    @FXML private Label unitsSoldValue;
    @FXML private Label averageOrderValue;
    @FXML private Label revenueChartCaption;
    @FXML private Label ordersChartCaption;
    @FXML private Label revenueChartEmpty;
    @FXML private Label ordersChartEmpty;
    @FXML private BarChart<String, Number> revenueChart;
    @FXML private LineChart<String, Number> ordersChart;
    @FXML private TableView<TopProduct> productTable;
    @FXML private TableColumn<TopProduct, String> productRankColumn;
    @FXML private TableColumn<TopProduct, String> productNameColumn;
    @FXML private TableColumn<TopProduct, String> productUnitsColumn;
    @FXML private TableColumn<TopProduct, String> productRevenueColumn;
    @FXML private TableView<TopCustomer> customerTable;
    @FXML private TableColumn<TopCustomer, String> customerRankColumn;
    @FXML private TableColumn<TopCustomer, String> customerNameColumn;
    @FXML private TableColumn<TopCustomer, String> customerOrdersColumn;
    @FXML private TableColumn<TopCustomer, String> customerSpentColumn;
    @FXML private TableView<TopCategory> categoryTable;
    @FXML private TableColumn<TopCategory, String> categoryRankColumn;
    @FXML private TableColumn<TopCategory, String> categoryNameColumn;
    @FXML private TableColumn<TopCategory, String> categoryUnitsColumn;
    @FXML private TableColumn<TopCategory, String> categoryRevenueColumn;
    @FXML private Label inventoryValue;
    @FXML private Label stockUnitsValue;
    @FXML private Label lowStockValue;
    @FXML private Label lowStockCaption;
    @FXML private Label lowStockEmpty;
    @FXML private TableView<LowStockItem> lowStockTable;
    @FXML private TableColumn<LowStockItem, String> lowNameColumn;
    @FXML private TableColumn<LowStockItem, String> lowCategoryColumn;
    @FXML private TableColumn<LowStockItem, String> lowQuantityColumn;
    @FXML private TableColumn<LowStockItem, String> lowMinimumColumn;
    @FXML private TableColumn<LowStockItem, StockStatus> lowStatusColumn;

    private ReportService service;
    /** Counts the loads started; a result that arrives after a newer load was started is dropped. */
    private long generation;
    private SalesReport shown;

    @FXML
    private void initialize() {
        service = AppContext.reports();
        periodFilter.setItems(FXCollections.observableArrayList(ReportPeriod.values()));
        periodFilter.setValue(ReportPeriod.LAST_30_DAYS);
        periodFilter.valueProperty().addListener((obs, old, now) -> refresh());

        rankColumn(productRankColumn);
        nameColumn(productNameColumn, TopProduct::name);
        productUnitsColumn.setCellValueFactory(c -> text(Format.number(c.getValue().units())));
        productRevenueColumn.setCellValueFactory(c -> text(Format.money(c.getValue().revenue())));
        rankColumn(customerRankColumn);
        nameColumn(customerNameColumn, TopCustomer::name);
        customerOrdersColumn.setCellValueFactory(c -> text(Format.number(c.getValue().orders())));
        customerSpentColumn.setCellValueFactory(c -> text(Format.money(c.getValue().spent())));
        rankColumn(categoryRankColumn);
        nameColumn(categoryNameColumn, TopCategory::name);
        categoryUnitsColumn.setCellValueFactory(c -> text(Format.number(c.getValue().units())));
        categoryRevenueColumn.setCellValueFactory(c -> text(Format.money(c.getValue().revenue())));
        nameColumn(lowNameColumn, LowStockItem::productName);
        nameColumn(lowCategoryColumn, LowStockItem::categoryName);
        lowQuantityColumn.setCellValueFactory(c -> text(Format.number(c.getValue().quantity())));
        lowMinimumColumn.setCellValueFactory(c -> text(Format.number(c.getValue().threshold())));
        lowStatusColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().status()));
        lowStatusColumn.setCellFactory(c -> TableCells.badge(StockStatus::label, ProductsController::badgeStyle));

        Charts.limitBarWidth(revenueChart);
        axisLabels(revenueChart.getYAxis(), value -> Format.moneyWhole(value.doubleValue()));
        axisLabels(ordersChart.getYAxis(), value -> Format.number(value.longValue()));
        TableCells.fitHeadings(productTable, customerTable, categoryTable, lowStockTable);
        refresh();
    }

    /** For tests: reads the report with another service (for example one with a fixed clock) and shows it. */
    void useService(ReportService other) {
        service = other;
        refresh();
    }

    /** The report on the page now, or null while none was shown; for tests. */
    SalesReport shown() {
        return shown;
    }

    private void refresh() {
        ReportPeriod period = periodFilter.getValue();
        long thisLoad = ++generation;
        rangeLabel.setText(Messages.get("reports.loading"));
        ReportService reports = service;
        Async.run(() -> reports.load(period),
                report -> {
                    if (thisLoad == generation) {
                        display(report);
                    }
                },
                error -> {
                    if (thisLoad == generation) {
                        showError(error);
                    }
                });
    }

    private void display(SalesReport report) {
        hideError();
        rangeLabel.setText(report.from() == null ? Messages.get("reports.allOrders")
                : report.from().equals(report.to()) ? Format.date(report.to())
                : Format.date(report.from()) + " – " + Format.date(report.to()));
        totalOrdersValue.setText(Format.number(report.totalOrders()));
        completedOrdersValue.setText(Format.number(report.completedOrders()));
        cancelledOrdersValue.setText(Format.number(report.cancelledOrders()));
        revenueValue.setText(Format.money(report.revenue()));
        unitsSoldValue.setText(Format.number(report.unitsSold()));
        averageOrderValue.setText(Format.money(report.averageOrder()));

        revenueChartCaption.setText(Messages.get(report.byMonth()
                ? "reports.revenueChart.perMonth" : "reports.revenueChart.perDay"));
        ordersChartCaption.setText(Messages.get(report.byMonth()
                ? "reports.ordersChart.perMonth" : "reports.ordersChart.perDay"));
        XYChart.Series<String, Number> revenue = new XYChart.Series<>();
        XYChart.Series<String, Number> orders = new XYChart.Series<>();
        for (SalesPoint point : report.timeline()) {
            String label = report.byMonth() ? Format.month(point.period()) : Format.day(point.period());
            revenue.getData().add(new XYChart.Data<>(label, point.revenue().doubleValue()));
            orders.getData().add(new XYChart.Data<>(label, point.orders()));
        }
        revenueChart.getData().setAll(List.of(revenue));
        ordersChart.getData().setAll(List.of(orders));
        wholeNumbers((NumberAxis) ordersChart.getYAxis(),
                report.timeline().stream().mapToLong(SalesPoint::orders).max().orElse(0));
        Charts.installTooltips(revenueChart, value -> Format.money(value.doubleValue()));
        Charts.installTooltips(ordersChart, value -> Messages.count("count.orders", value.longValue()));
        showCharts(report.hasSales());

        productTable.setItems(FXCollections.observableArrayList(report.topProducts()));
        customerTable.setItems(FXCollections.observableArrayList(report.topCustomers()));
        categoryTable.setItems(FXCollections.observableArrayList(report.topCategories()));
        display(report.inventory());
        shown = report;
    }

    private void display(Inventory inventory) {
        List<LowStockItem> lowStock = inventory.lowStock();
        inventoryValue.setText(Format.money(inventory.value()));
        stockUnitsValue.setText(Format.number(inventory.units()));
        lowStockValue.setText(Format.number(lowStock.size()));
        showLowStock(lowStock);
    }

    /** Fills the low-stock table, makes it high enough for its rows and says in the caption when there are more. */
    private void showLowStock(List<LowStockItem> items) {
        int rows = Math.clamp(items.size(), MIN_LOW_STOCK_ROWS, MAX_LOW_STOCK_ROWS);
        double height = HEADER_HEIGHT + rows * ROW_HEIGHT;
        lowStockTable.setMinHeight(height);
        lowStockTable.setPrefHeight(height);
        lowStockTable.setItems(FXCollections.observableArrayList(items));
        lowStockCaption.setText(items.size() > MAX_LOW_STOCK_ROWS
                ? Messages.get("reports.lowStockReport.more", Format.number(items.size())) : Messages.get("reports.lowStockReport.hint"));
    }

    /** Clears every figure, so no number of another period stays on screen next to the error. */
    private void showError(Throwable error) {
        String reason = error instanceof DataAccessException
                ? error.getMessage() : Messages.get("reports.notLoaded.unexpected");
        errorLabel.setText(Messages.get("reports.notLoaded", reason));
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        rangeLabel.setText("");
        for (Label value : List.of(totalOrdersValue, completedOrdersValue, cancelledOrdersValue,
                revenueValue, unitsSoldValue, averageOrderValue, inventoryValue, stockUnitsValue, lowStockValue)) {
            value.setText(NO_VALUE);
        }
        revenueChart.getData().clear();
        ordersChart.getData().clear();
        showCharts(false);
        revenueChartEmpty.setText(Messages.get("reports.notLoaded.short"));
        ordersChartEmpty.setText(Messages.get("reports.notLoaded.short"));
        productTable.getItems().clear();
        customerTable.getItems().clear();
        categoryTable.getItems().clear();
        showLowStock(List.of());
        lowStockEmpty.setText(Messages.get("reports.notLoaded.short"));
        shown = null;
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        revenueChartEmpty.setText(Messages.get("reports.noOrders"));
        ordersChartEmpty.setText(Messages.get("reports.noOrders"));
        lowStockEmpty.setText(Messages.get("reports.noLowStock"));
    }

    private void showCharts(boolean visible) {
        revenueChart.setVisible(visible);
        ordersChart.setVisible(visible);
        revenueChartEmpty.setVisible(!visible);
        ordersChartEmpty.setVisible(!visible);
    }

    /** Shows 1, 2, 3… in the rows that have an item. */
    private static <T> void rankColumn(TableColumn<T, String> column) {
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || getTableRow() == null || getTableRow().getItem() == null
                        ? null : String.valueOf(getIndex() + 1));
            }
        });
    }

    /** Shows a name with the whole name in a tooltip, because a long name is cut off in a narrow column. */
    private static <T> void nameColumn(TableColumn<T, String> column, Function<T, String> name) {
        column.setCellValueFactory(c -> text(name.apply(c.getValue())));
        column.setCellFactory(c -> TableCells.optionalText());
    }

    /** Orders are counted in whole numbers; the axis would also draw lines for 0.5 and 1.5 by itself. */
    static void wholeNumbers(NumberAxis axis, long highest) {
        long step = 1;
        for (int i = 0; highest / step >= 6; i++) {
            step = i % 3 == 1 ? step / 2 * 5 : step * 2; // 1, 2, 5, 10, 20, 50…
        }
        axis.setAutoRanging(false);
        axis.setLowerBound(0);
        axis.setUpperBound((highest / step + 1) * step);
        axis.setTickUnit(step);
    }

    private static void axisLabels(Axis<Number> axis, Function<Number, String> format) {
        ((NumberAxis) axis).setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) { return format.apply(value); }
            @Override public Number fromString(String text) { throw new UnsupportedOperationException(); }
        });
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
}
