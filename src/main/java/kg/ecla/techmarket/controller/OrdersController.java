package kg.ecla.techmarket.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Converters;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.RowActions;
import kg.ecla.techmarket.util.TableCells;

/**
 * Orders page: table with search by order number or customer name and a status filter, new order, details
 * and cancellation. Saving, cancelling and the stock changes happen in {@link OrderService}, each in one
 * transaction; this page only asks and shows the result. Like the other pages, the queries run directly on
 * the JavaFX thread (local SQLite).
 */
public class OrdersController {

    /** Everything on this page that opens a modal window. Tests replace it, because showAndWait() blocks. */
    interface Dialogs {
        Optional<Order> createOrder();

        void showDetails(OrderDetails details);

        boolean confirmCancel(Order order);

        void showError(String message);
    }

    /** An entry of the status filter; {@code status == null} means all statuses. */
    record StatusChoice(String label, OrderStatus status) {
    }

    static final StatusChoice ALL_STATUSES = new StatusChoice("All statuses", null);

    @FXML private Label statusLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<StatusChoice> statusFilter;
    @FXML private Hyperlink clearFiltersLink;
    @FXML private Label countLabel;
    @FXML private TableView<Order> orderTable;
    @FXML private Label placeholderLabel;
    @FXML private TableColumn<Order, Long> numberColumn;
    @FXML private TableColumn<Order, String> customerColumn;
    @FXML private TableColumn<Order, String> dateColumn;
    @FXML private TableColumn<Order, Integer> itemsColumn;
    @FXML private TableColumn<Order, BigDecimal> totalColumn;
    @FXML private TableColumn<Order, OrderStatus> statusColumn;
    @FXML private TableColumn<Order, Order> actionsColumn;

    private final OrderService orderService = AppContext.orders();
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private Dialogs dialogs = new WindowDialogs();
    private boolean suppressReload;

    @FXML
    private void initialize() {
        configureColumns();
        SortedList<Order> sorted = new SortedList<>(orders);
        sorted.comparatorProperty().bind(orderTable.comparatorProperty());
        orderTable.setItems(sorted);
        // Double-click or Enter opens the details. The Delete key does nothing here: orders are cancelled, not deleted.
        RowActions.installKeys(orderTable, this::view, null);
        Flash.hideWhenEmpty(statusLabel);
        List<StatusChoice> choices = new ArrayList<>();
        choices.add(ALL_STATUSES);
        for (OrderStatus status : OrderStatus.values()) {
            choices.add(new StatusChoice(status.label(), status));
        }
        statusFilter.setConverter(Converters.displayText(StatusChoice::label));
        statusFilter.getItems().setAll(choices);
        statusFilter.setValue(ALL_STATUSES);
        statusFilter.valueProperty().addListener((obs, old, now) -> reloadUnlessSuppressed());
        searchField.textProperty().addListener((obs, old, now) -> reloadUnlessSuppressed());
        reload();
    }

    void setDialogs(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    @FXML
    private void onNewOrder() {
        dialogs.createOrder().ifPresent(created -> {
            reload();
            select(created.id());
            Flash.show(statusLabel, "Order " + created.number() + " created: " + Format.money(created.total()));
        });
    }

    @FXML
    private void onClearFilters() {
        suppressReload = true;
        try {
            searchField.clear();
            statusFilter.setValue(ALL_STATUSES);
        } finally {
            suppressReload = false;
        }
        reload();
    }

    /** Shows the order's details, read again from the database. */
    void view(Order order) {
        try {
            dialogs.showDetails(orderService.details(order.id()));
        } catch (ValidationException e) {
            reload(); // the order is gone: take it off the table too
            dialogs.showError(e.getMessage());
        } catch (DataAccessException e) {
            dialogs.showError("Could not load the order: " + e.getMessage());
        }
    }

    /** Cancels the order after the user confirms; the service returns its products to stock. */
    void cancel(Order order) {
        if (!dialogs.confirmCancel(order)) {
            return;
        }
        try {
            Order cancelled = orderService.cancel(order.id());
            reload();
            select(cancelled.id());
            Flash.show(statusLabel, "Order " + cancelled.number() + " cancelled; its products are back in stock");
        } catch (ValidationException e) {
            // Refresh first, so the table behind the message is current (for example cancelled in another window).
            reload();
            select(order.id());
            dialogs.showError(e.getMessage());
        } catch (DataAccessException e) {
            dialogs.showError("Could not cancel the order: " + e.getMessage());
        }
    }

    /** The question asked before an order is cancelled. */
    static String cancelQuestion(Order order) {
        String units = order.itemCount() == 1 ? "1 unit" : order.itemCount() + " units";
        return "Order " + order.number() + " for \"" + order.customerName() + "\" (" + Format.money(order.total())
                + ") will be marked as cancelled, and its " + units + " will be returned to stock. "
                + "This cannot be undone.";
    }

    /** The badge colour of a status: green, amber or red. Also used by the details window. */
    static String badgeStyle(OrderStatus status) {
        return switch (status) {
            case COMPLETED -> "badge-success";
            case PENDING -> "badge-warn";
            case CANCELLED -> "badge-danger";
        };
    }

    private void reloadUnlessSuppressed() {
        if (!suppressReload) {
            reload();
        }
    }

    private void reload() {
        boolean filtered = isFiltered();
        try {
            orders.setAll(orderService.search(searchField.getText(), selectedStatus()));
            placeholderLabel.setText(filtered ? "No orders match your search."
                    : "No orders yet. Click \"New order\" to create the first one.");
        } catch (DataAccessException e) {
            orders.clear();
            placeholderLabel.setText("Could not load orders: " + e.getMessage());
        }
        countLabel.setText(orders.size() == 1 ? "1 order" : orders.size() + " orders");
        clearFiltersLink.setVisible(filtered);
        clearFiltersLink.setManaged(filtered);
    }

    private OrderStatus selectedStatus() {
        StatusChoice choice = statusFilter.getValue();
        return choice == null ? null : choice.status();
    }

    private boolean isFiltered() {
        return !searchField.getText().isBlank() || selectedStatus() != null;
    }

    private void select(long id) {
        orderTable.getItems().stream().filter(o -> o.id() == id).findFirst().ifPresent(o -> {
            orderTable.getSelectionModel().select(o);
            orderTable.scrollTo(o);
        });
    }

    private void configureColumns() {
        // Typed values (not formatted strings) so that sorting by number, items or total is numeric.
        numberColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().id()));
        numberColumn.setCellFactory(column -> TableCells.formatted(id -> "#" + id));
        customerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().customerName()));
        dateColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().orderDate()));
        itemsColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().itemCount()));
        totalColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().total()));
        totalColumn.setCellFactory(column -> TableCells.money());
        statusColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().status()));
        statusColumn.setCellFactory(column -> new StatusCell());
        actionsColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        actionsColumn.setCellFactory(column -> new ActionsCell());
    }

    private Window owner() {
        Scene scene = orderTable.getScene();
        return scene == null ? null : scene.getWindow();
    }

    /** Coloured badge: green "Completed", red "Cancelled", amber "Pending". */
    private static final class StatusCell extends TableCell<Order, OrderStatus> {
        private final Label badge = new Label();

        @Override
        protected void updateItem(OrderStatus status, boolean empty) {
            super.updateItem(status, empty);
            if (empty || status == null) {
                setGraphic(null);
                return;
            }
            badge.setText(status.label());
            badge.getStyleClass().setAll("badge", badgeStyle(status));
            setGraphic(badge);
        }
    }

    /** "View" in every row and "Cancel order" in the rows of orders that are not cancelled yet. */
    private final class ActionsCell extends TableCell<Order, Order> {
        private final Button cancelButton = new Button("Cancel order");
        private final HBox buttons;

        ActionsCell() {
            Button viewButton = new Button("View");
            viewButton.getStyleClass().addAll("table-action", "view-action");
            viewButton.setOnAction(e -> view(getItem()));
            cancelButton.getStyleClass().addAll("table-action", "table-action-danger", "cancel-action");
            cancelButton.setOnAction(e -> cancel(getItem()));
            buttons = new HBox(8, viewButton, cancelButton);
            buttons.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Order order, boolean empty) {
            super.updateItem(order, empty);
            if (empty || order == null) {
                setGraphic(null);
                return;
            }
            boolean cancellable = !order.isCancelled();
            cancelButton.setVisible(cancellable);
            cancelButton.setManaged(cancellable);
            setGraphic(buttons);
        }
    }

    /** The real dialogs: the new-order form, the order details, the cancel confirmation and error alerts. */
    private final class WindowDialogs implements Dialogs {
        @Override
        public Optional<Order> createOrder() {
            return new OrderFormDialog(owner(), orderService, AppContext.customers(), AppContext.products())
                    .showAndWait();
        }

        @Override
        public void showDetails(OrderDetails details) {
            new OrderDetailsDialog(owner(), details).showAndWait();
        }

        @Override
        public boolean confirmCancel(Order order) {
            return Alerts.confirmAction(owner(), "Cancel order " + order.number() + "?", cancelQuestion(order),
                    "Cancel order", "Keep order");
        }

        @Override
        public void showError(String message) {
            Alerts.error(owner(), message);
        }
    }
}
