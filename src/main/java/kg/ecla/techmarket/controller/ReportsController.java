package kg.ecla.techmarket.controller;

import java.util.List;
import java.util.function.Function;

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
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.SalesReport;
import kg.ecla.techmarket.model.TopCustomer;
import kg.ecla.techmarket.model.TopProduct;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.ReportService;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Format;

/**
 * Reports page: summary cards, two charts over time and the top products and customers for a date filter.
 * The report is read on a worker thread each time the page opens and each time the filter changes.
 */
public class ReportsController {

    private static final String NO_VALUE = "—";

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
        productNameColumn.setCellValueFactory(c -> text(c.getValue().name()));
        productUnitsColumn.setCellValueFactory(c -> text(String.valueOf(c.getValue().units())));
        productRevenueColumn.setCellValueFactory(c -> text(Format.money(c.getValue().revenue())));
        rankColumn(customerRankColumn);
        customerNameColumn.setCellValueFactory(c -> text(c.getValue().name()));
        customerOrdersColumn.setCellValueFactory(c -> text(String.valueOf(c.getValue().orders())));
        customerSpentColumn.setCellValueFactory(c -> text(Format.money(c.getValue().spent())));

        axisLabels(revenueChart.getYAxis(), value -> Format.moneyWhole(value.doubleValue()));
        // Order counts are whole numbers: ticks between them (0.5, 1.5) get no label.
        axisLabels(ordersChart.getYAxis(), value -> value.doubleValue() == Math.rint(value.doubleValue())
                ? String.valueOf(value.longValue()) : "");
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
        rangeLabel.setText("Loading…");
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
        rangeLabel.setText(report.from() == null ? "All orders"
                : report.from().equals(report.to()) ? Format.date(report.to())
                : Format.date(report.from()) + " – " + Format.date(report.to()));
        totalOrdersValue.setText(String.valueOf(report.totalOrders()));
        completedOrdersValue.setText(String.valueOf(report.completedOrders()));
        cancelledOrdersValue.setText(String.valueOf(report.cancelledOrders()));
        revenueValue.setText(Format.money(report.revenue()));
        unitsSoldValue.setText(String.valueOf(report.unitsSold()));
        averageOrderValue.setText(Format.money(report.averageOrder()));

        String per = report.byMonth() ? "month" : "day";
        revenueChartCaption.setText("Revenue of completed orders per " + per);
        ordersChartCaption.setText("Completed orders per " + per);
        XYChart.Series<String, Number> revenue = new XYChart.Series<>();
        XYChart.Series<String, Number> orders = new XYChart.Series<>();
        for (SalesPoint point : report.timeline()) {
            String label = report.byMonth() ? Format.month(point.period()) : Format.day(point.period());
            revenue.getData().add(new XYChart.Data<>(label, point.revenue().doubleValue()));
            orders.getData().add(new XYChart.Data<>(label, point.orders()));
        }
        revenueChart.getData().setAll(List.of(revenue));
        ordersChart.getData().setAll(List.of(orders));
        showCharts(report.hasSales());

        productTable.setItems(FXCollections.observableArrayList(report.topProducts()));
        customerTable.setItems(FXCollections.observableArrayList(report.topCustomers()));
        shown = report;
    }

    /** Clears every figure, so no number of another period stays on screen next to the error. */
    private void showError(Throwable error) {
        String reason = error instanceof DataAccessException ? error.getMessage() : "an unexpected error occurred";
        errorLabel.setText("Could not load the report: " + reason
                + ". Open the page again or choose another period to retry.");
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        rangeLabel.setText("");
        for (Label value : List.of(totalOrdersValue, completedOrdersValue, cancelledOrdersValue,
                revenueValue, unitsSoldValue, averageOrderValue)) {
            value.setText(NO_VALUE);
        }
        revenueChart.getData().clear();
        ordersChart.getData().clear();
        showCharts(false);
        revenueChartEmpty.setText("The report could not be loaded.");
        ordersChartEmpty.setText("The report could not be loaded.");
        productTable.getItems().clear();
        customerTable.getItems().clear();
        shown = null;
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        revenueChartEmpty.setText("No completed orders in this period.");
        ordersChartEmpty.setText("No completed orders in this period.");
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
