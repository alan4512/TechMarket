package kg.ecla.techmarket.controller;

import java.math.BigDecimal;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.TableCells;

/**
 * The order details shown inside {@link OrderDetailsDialog}: number, date, status, the customer's contact
 * details and the lines with the prices stored in the order. Nothing here can be edited.
 */
public class OrderDetailsController {

    static final String CANCELLED_NOTICE = "This order was cancelled. Its products were returned to stock.";
    static final String UNAVAILABLE_NOTICE = "This customer's phone and address cannot be shown: they were "
            + "encrypted by another account or changed outside TechMarket.";

    @FXML private Label titleLabel;
    @FXML private Label statusBadge;
    @FXML private Label dateLabel;
    @FXML private Label cancelledNotice;
    @FXML private Label customerNameLabel;
    @FXML private Label phoneLabel;
    @FXML private Label emailLabel;
    @FXML private Label addressLabel;
    @FXML private Label unavailableNotice;
    @FXML private TableView<OrderItem> itemsTable;
    @FXML private TableColumn<OrderItem, String> productColumn;
    @FXML private TableColumn<OrderItem, Integer> quantityColumn;
    @FXML private TableColumn<OrderItem, BigDecimal> priceColumn;
    @FXML private TableColumn<OrderItem, BigDecimal> subtotalColumn;
    @FXML private Label itemsSummary;
    @FXML private Label totalLabel;

    @FXML
    private void initialize() {
        Flash.hideWhenEmpty(cancelledNotice);
        Flash.hideWhenEmpty(unavailableNotice);
        productColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().productName()));
        quantityColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().quantity()));
        priceColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().unitPrice()));
        priceColumn.setCellFactory(column -> TableCells.money());
        subtotalColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().subtotal()));
        subtotalColumn.setCellFactory(column -> TableCells.money());
    }

    void show(OrderDetails details) {
        Order order = details.order();
        titleLabel.setText("Order " + order.number());
        statusBadge.setText(order.status().label());
        statusBadge.getStyleClass().setAll("badge", OrdersController.badgeStyle(order.status()));
        dateLabel.setText("Created on " + order.orderDate());
        cancelledNotice.setText(order.isCancelled() ? CANCELLED_NOTICE : "");

        Customer customer = details.customer();
        boolean unavailable = customer.sensitiveDataUnavailable();
        customerNameLabel.setText(customer.name());
        showValue(phoneLabel, customer.phone(), unavailable);
        showValue(emailLabel, customer.email(), false);
        showValue(addressLabel, customer.address(), unavailable);
        unavailableNotice.setText(unavailable ? UNAVAILABLE_NOTICE : "");

        itemsTable.getItems().setAll(details.items());
        int units = details.items().stream().mapToInt(OrderItem::quantity).sum();
        itemsSummary.setText((details.items().size() == 1 ? "1 product" : details.items().size() + " products")
                + ", " + (units == 1 ? "1 unit" : units + " units"));
        totalLabel.setText(Format.money(order.total()));
    }

    /**
     * The value, or a muted "Unavailable" when the encrypted value could not be decrypted, or a muted dash
     * when there is none; never the stored ciphertext.
     */
    private static void showValue(Label label, String value, boolean unavailable) {
        boolean missing = value == null || value.isBlank();
        label.setText(!missing ? value : unavailable ? CustomersController.UNAVAILABLE : TableCells.DASH);
        label.getStyleClass().remove("muted");
        if (missing) {
            label.getStyleClass().add("muted");
        }
    }
}
