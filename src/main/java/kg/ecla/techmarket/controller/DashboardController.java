package kg.ecla.techmarket.controller;

import java.util.List;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.StringConverter;

import kg.ecla.techmarket.model.DashboardData;
import kg.ecla.techmarket.model.LowStockItem;
import kg.ecla.techmarket.model.MonthlySales;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.RecentOrder;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Charts;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.TableCells;

/** Dashboard: statistic cards, sales chart, low-stock list and recent orders (all from the database). */
public class DashboardController {

    @FXML private Label welcomeLabel;
    @FXML private Label productsValue;
    @FXML private Label customersValue;
    @FXML private Label ordersValue;
    @FXML private Label revenueValue;
    @FXML private Label lowStockValue;
    @FXML private Label chartEmptyLabel;
    @FXML private BarChart<String, Number> salesChart;
    @FXML private TableView<LowStockItem> lowStockTable;
    @FXML private TableColumn<LowStockItem, String> lowNameColumn;
    @FXML private TableColumn<LowStockItem, String> lowCategoryColumn;
    @FXML private TableColumn<LowStockItem, String> lowQtyColumn;
    @FXML private TableView<RecentOrder> ordersTable;
    @FXML private TableColumn<RecentOrder, String> orderIdColumn;
    @FXML private TableColumn<RecentOrder, String> orderCustomerColumn;
    @FXML private TableColumn<RecentOrder, String> orderDateColumn;
    @FXML private TableColumn<RecentOrder, String> orderTotalColumn;
    @FXML private TableColumn<RecentOrder, OrderStatus> orderStatusColumn;

    @FXML
    private void initialize() {
        welcomeLabel.setText(Messages.get("dashboard.welcome", Session.user().username()));
        revenueValue.setText(Format.money(0));
        lowNameColumn.setCellValueFactory(c -> text(c.getValue().productName()));
        lowNameColumn.setCellFactory(column -> TableCells.optionalText());
        lowCategoryColumn.setCellValueFactory(c -> text(c.getValue().categoryName()));
        lowCategoryColumn.setCellFactory(column -> TableCells.optionalText());
        lowQtyColumn.setCellValueFactory(c -> text(
                Format.number(c.getValue().quantity()) + " / " + Format.number(c.getValue().threshold())));
        orderIdColumn.setCellValueFactory(c -> text("#" + c.getValue().orderId()));
        orderCustomerColumn.setCellValueFactory(c -> text(c.getValue().customerName()));
        orderCustomerColumn.setCellFactory(column -> TableCells.optionalText());
        orderDateColumn.setCellValueFactory(c -> text(Format.date(c.getValue().orderDate())));
        orderTotalColumn.setCellValueFactory(c -> text(Format.money(c.getValue().total())));
        orderStatusColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(OrderStatus.valueOf(c.getValue().status())));
        orderStatusColumn.setCellFactory(column -> TableCells.badge(OrderStatus::label, OrdersController::badgeStyle));
        Charts.limitBarWidth(salesChart);
        ((NumberAxis) salesChart.getYAxis()).setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) { return Format.moneyWhole(value.doubleValue()); }
            @Override public Number fromString(String text) { throw new UnsupportedOperationException(); }
        });
        TableCells.fitHeadings(lowStockTable, ordersTable);
        Async.run(AppContext.dashboard()::load, this::display, e -> welcomeLabel.setText(Messages.get("dashboard.notLoaded")));
    }

    private void display(DashboardData data) {
        productsValue.setText(Format.number(data.productCount()));
        customersValue.setText(Format.number(data.customerCount()));
        ordersValue.setText(Format.number(data.orderCount()));
        revenueValue.setText(Format.money(data.revenue()));
        lowStockValue.setText(Format.number(data.lowStockCount()));
        lowStockTable.setItems(FXCollections.observableArrayList(data.lowStock()));
        ordersTable.setItems(FXCollections.observableArrayList(data.recentOrders()));
        showChart(data);
    }

    private void showChart(DashboardData data) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (MonthlySales m : data.monthlySales()) {
            series.getData().add(new XYChart.Data<>(Format.month(m.month()), m.revenue()));
        }
        salesChart.getData().setAll(List.of(series));
        boolean empty = data.monthlySales().isEmpty();
        chartEmptyLabel.setVisible(empty);
        salesChart.setVisible(!empty);
        Charts.installTooltips(salesChart, value -> Format.money(value.doubleValue()));
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
}
