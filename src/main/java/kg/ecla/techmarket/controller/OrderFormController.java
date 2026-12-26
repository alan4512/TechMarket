package kg.ecla.techmarket.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Converters;
import kg.ecla.techmarket.util.FieldErrors;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Icon;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.RowActions;
import kg.ecla.techmarket.util.TableCells;

/**
 * The "New order" form shown inside {@link OrderFormDialog}: a customer, then products with their quantities.
 * Each line shows the product's current price and the line's subtotal, and the summary shows the total; both
 * follow every change. The rules themselves are checked by {@link OrderService}, not here.
 */
public class OrderFormController {

    @FXML private Label formError;
    @FXML private ComboBox<Customer> customerBox;
    @FXML private Label customerError;
    @FXML private ComboBox<Product> productBox;
    @FXML private Label productError;
    @FXML private TextField quantityField;
    @FXML private Label quantityError;
    @FXML private TableView<OrderItem> itemsTable;
    @FXML private TableColumn<OrderItem, String> itemProductColumn;
    @FXML private TableColumn<OrderItem, BigDecimal> itemPriceColumn;
    @FXML private TableColumn<OrderItem, Integer> itemQuantityColumn;
    @FXML private TableColumn<OrderItem, BigDecimal> itemSubtotalColumn;
    @FXML private TableColumn<OrderItem, OrderItem> itemRemoveColumn;
    @FXML private Label itemsError;
    @FXML private Label summaryCustomer;
    @FXML private Label summaryItems;
    @FXML private Label totalLabel;

    private final ObservableList<OrderItem> items = FXCollections.observableArrayList();
    private FieldErrors errors;
    private OrderService orderService;
    private ProductService productService;

    @FXML
    private void initialize() {
        customerBox.setConverter(Converters.displayText(OrderFormController::customerText));
        productBox.setConverter(Converters.displayText(OrderFormController::productText));
        errors = new FieldErrors(formError)
                .add(OrderService.CUSTOMER, customerBox, customerError)
                .add(OrderService.PRODUCT, productBox, productError)
                .add(OrderService.QUANTITY, quantityField, quantityError)
                .add(OrderService.ITEMS, itemsTable, itemsError);
        configureItemColumns();
        itemsTable.setItems(items);
        TableCells.fitHeadings(itemsTable);
        items.addListener((ListChangeListener<OrderItem>) change -> {
            errors.clear(OrderService.ITEMS);
            updateSummary();
        });
        customerBox.valueProperty().addListener((obs, old, now) -> updateSummary());
        // Enter in the quantity field adds the line. The event is consumed, so that the same Enter does not
        // also press the dialog's default button and create the order.
        quantityField.setOnAction(event -> {
            onAddItem();
            event.consume();
        });
        quantityField.setText("1");
        updateSummary();
    }

    /** Loads the customers and products to choose from. */
    void init(OrderService orders, CustomerService customers, ProductService products) {
        this.orderService = orders;
        this.productService = products;
        try {
            customerBox.getItems().setAll(customers.search(""));
            if (customerBox.getItems().isEmpty()) {
                customerBox.setPromptText(Messages.get("order.new.noCustomers"));
            }
            reloadProducts();
        } catch (DataAccessException e) {
            formError.setText(Messages.get("order.new.notLoaded", e.getMessage()));
        }
        Platform.runLater(customerBox::requestFocus);
    }

    Long customerId() {
        Customer customer = customerBox.getValue();
        return customer == null ? null : customer.id();
    }

    List<OrderItem> items() {
        return List.copyOf(items);
    }

    /**
     * Shows why the order was not saved. The products are read again first: when the stock or a price changed
     * in another window, the window then shows the current values, and the lines get the current prices.
     */
    void showErrors(ValidationException e) {
        try {
            reloadProducts();
        } catch (DataAccessException ignored) {
            // The message below is still shown; the next save reports the database problem by itself.
        }
        errors.show(e);
    }

    @FXML
    private void onAddItem() {
        try {
            items.add(orderService.newItem(productBox.getValue(), quantityField.getText(), List.copyOf(items)));
            productBox.setValue(null);
            quantityField.setText("1");
            productBox.requestFocus();
        } catch (ValidationException e) {
            errors.show(e);
        }
    }

    private void reloadProducts() {
        Product selected = productBox.getValue();
        List<Product> products = productService.search("", null);
        productBox.getItems().setAll(products);
        if (products.isEmpty()) {
            productBox.setPromptText(Messages.get("order.new.noProducts"));
        }
        Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::id, Function.identity()));
        if (selected != null && byId.containsKey(selected.id())) {
            productBox.setValue(byId.get(selected.id()));
        }
        // Quantities stay as entered; names and prices become the current ones.
        for (int i = 0; i < items.size(); i++) {
            OrderItem item = items.get(i);
            Product product = byId.get(item.productId());
            if (product != null && (product.price().compareTo(item.unitPrice()) != 0
                    || !product.name().equals(item.productName()))) {
                items.set(i, new OrderItem(product.id(), product.name(), item.quantity(), product.price()));
            }
        }
    }

    private void updateSummary() {
        Customer customer = customerBox.getValue();
        summaryCustomer.setText(customer == null ? Messages.get("order.summary.noCustomer")
                : Messages.get("order.summary.customer", customer.name()));
        int units = items.stream().mapToInt(OrderItem::quantity).sum();
        summaryItems.setText(items.isEmpty() ? Messages.get("order.summary.noItems")
                : Messages.get("count.productsAndUnits", Messages.count("count.products", items.size()),
                        Messages.count("count.units", units)));
        totalLabel.setText(Format.money(OrderItem.totalOf(items)));
    }

    private void configureItemColumns() {
        itemProductColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().productName()));
        itemProductColumn.setCellFactory(column -> TableCells.optionalText());
        itemPriceColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().unitPrice()));
        itemPriceColumn.setCellFactory(column -> TableCells.money());
        itemQuantityColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().quantity()));
        itemQuantityColumn.setCellFactory(column -> TableCells.number());
        itemSubtotalColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().subtotal()));
        itemSubtotalColumn.setCellFactory(column -> TableCells.money());
        itemRemoveColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        itemRemoveColumn.setCellFactory(column -> new RemoveCell());
    }

    /** In the customer list: the name, and the email if there is one (the phone is not shown here). */
    static String customerText(Customer customer) {
        return customer.email() == null ? customer.name() : customer.name() + " (" + customer.email() + ")";
    }

    /** In the product list: name, current price and stock, for example "MacBook Air 13 — $1,199.99 — 3 in stock". */
    static String productText(Product product) {
        String stock = product.quantity() == 0 ? Messages.get("count.outOfStock")
                : Messages.get("count.inStock", Format.number(product.quantity()));
        return product.name() + " — " + Format.money(product.price()) + " — " + stock;
    }

    /** A button to remove the line, in every line. */
    private final class RemoveCell extends TableCell<OrderItem, OrderItem> {
        private final Button removeButton = RowActions.button(Icon.Symbol.DELETE, Messages.get("order.removeItem"),
                "table-action-danger", "remove-action");

        RemoveCell() {
            removeButton.setOnAction(e -> items.remove(getItem()));
        }

        @Override
        protected void updateItem(OrderItem item, boolean empty) {
            super.updateItem(item, empty);
            setGraphic(empty || item == null ? null : removeButton);
        }
    }
}
