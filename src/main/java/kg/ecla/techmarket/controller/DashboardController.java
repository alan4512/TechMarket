package kg.ecla.techmarket.controller;

import java.util.List;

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
import kg.ecla.techmarket.model.RecentOrder;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Format;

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
    @FXML private TableColumn<RecentOrder, String> orderStatusColumn;

    @FXML
    private void initialize() {
        welcomeLabel.setText("Welcome back, " + Session.user().username());
        lowNameColumn.setCellValueFactory(c -> text(c.getValue().productName()));
        lowCategoryColumn.setCellValueFactory(c -> text(c.getValue().categoryName()));
        lowQtyColumn.setCellValueFactory(c -> text(c.getValue().quantity() + " / " + c.getValue().threshold()));
        orderIdColumn.setCellValueFactory(c -> text("#" + c.getValue().orderId()));
        orderCustomerColumn.setCellValueFactory(c -> text(c.getValue().customerName()));
        orderDateColumn.setCellValueFactory(c -> text(c.getValue().orderDate()));
        orderTotalColumn.setCellValueFactory(c -> text(Format.money(c.getValue().total())));
        orderStatusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        ((NumberAxis) salesChart.getYAxis()).setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) { return Format.moneyWhole(value.doubleValue()); }
            @Override public Number fromString(String text) { throw new UnsupportedOperationException(); }
        });
        Async.run(AppContext.dashboard()::load, this::display, e -> welcomeLabel.setText("Could not load data"));
    }

    private void display(DashboardData data) {
        productsValue.setText(String.valueOf(data.productCount()));
        customersValue.setText(String.valueOf(data.customerCount()));
        ordersValue.setText(String.valueOf(data.orderCount()));
        revenueValue.setText(Format.money(data.revenue()));
        lowStockValue.setText(String.valueOf(data.lowStockCount()));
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
    }

    private static SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
}
