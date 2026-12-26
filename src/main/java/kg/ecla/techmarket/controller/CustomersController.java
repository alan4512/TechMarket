package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.RowActions;
import kg.ecla.techmarket.util.TableCells;

/**
 * Customers page: table with search by name or email, add / edit / delete. The customers arrive here
 * already decrypted by the DAO; a phone or address that could not be decrypted is shown as "Unavailable",
 * never as ciphertext. A customer with orders cannot be deleted; the user is told why instead of being
 * asked to confirm. Like the other pages, the queries run directly on the JavaFX thread (local SQLite).
 */
public class CustomersController {

    /** Keys of {@link Messages}. */
    static final String UNAVAILABLE = "list.unavailable";
    static final String UNAVAILABLE_NOTICE = "customers.unavailable";

    /** Everything on this page that opens a modal window. Tests replace it, because showAndWait() blocks. */
    interface Dialogs {
        Optional<Customer> editCustomer(Customer customerOrNullForNew);

        boolean confirmDelete(Customer customer);

        void showError(String message);
    }

    @FXML private Label statusLabel;
    @FXML private TextField searchField;
    @FXML private Hyperlink clearSearchLink;
    @FXML private Label countLabel;
    @FXML private Label unavailableNotice;
    @FXML private TableView<Customer> customerTable;
    @FXML private Label placeholderLabel;
    @FXML private TableColumn<Customer, String> nameColumn;
    @FXML private TableColumn<Customer, String> phoneColumn;
    @FXML private TableColumn<Customer, String> emailColumn;
    @FXML private TableColumn<Customer, String> addressColumn;
    @FXML private TableColumn<Customer, Customer> actionsColumn;

    private final CustomerService customerService = AppContext.customers();
    private final ObservableList<Customer> customers = FXCollections.observableArrayList();
    private Dialogs dialogs = new WindowDialogs();

    @FXML
    private void initialize() {
        configureColumns();
        SortedList<Customer> sorted = new SortedList<>(customers);
        sorted.comparatorProperty().bind(customerTable.comparatorProperty());
        customerTable.setItems(sorted);
        TableCells.fitHeadings(customerTable);
        RowActions.install(customerTable, actionsColumn, this::edit, this::delete);
        Flash.hideWhenEmpty(statusLabel);
        Flash.hideWhenEmpty(unavailableNotice);
        searchField.textProperty().addListener((obs, old, now) -> reload());
        reload();
    }

    void setDialogs(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    @FXML
    private void onAdd() {
        dialogs.editCustomer(null).ifPresent(saved -> afterSave(saved, "customers.added"));
    }

    @FXML
    private void onClearSearch() {
        searchField.clear(); // the search listener reloads the table
    }

    void edit(Customer customer) {
        dialogs.editCustomer(customer).ifPresent(saved -> afterSave(saved, "customers.updated"));
    }

    void delete(Customer customer) {
        try {
            // A customer with orders gets the explanation right away, not "Are you sure?" first.
            customerService.checkCanDelete(customer.id());
            if (!dialogs.confirmDelete(customer)) {
                return;
            }
            customerService.delete(customer.id());
            reload();
            Flash.show(statusLabel, Messages.get("customers.deleted", customer.name()));
        } catch (ValidationException e) {
            // Refresh first, so the table behind the message is current (or a vanished customer is gone).
            reload();
            selectCustomer(customer.id());
            dialogs.showError(e.getMessage());
        } catch (DataAccessException e) {
            dialogs.showError(Messages.get("customers.delete.failed", e.getMessage()));
        }
    }

    private void afterSave(Customer saved, String messageKey) {
        reload();
        selectCustomer(saved.id());
        Flash.show(statusLabel, Messages.get(messageKey, saved.name()));
    }

    private void reload() {
        boolean searching = !searchField.getText().isBlank();
        try {
            customers.setAll(customerService.search(searchField.getText()));
            placeholderLabel.setText(Messages.get(searching ? "customers.noMatch" : "customers.empty"));
        } catch (DataAccessException e) {
            customers.clear();
            placeholderLabel.setText(Messages.get("customers.notLoaded", e.getMessage()));
        }
        boolean someUnavailable = customers.stream().anyMatch(Customer::sensitiveDataUnavailable);
        unavailableNotice.setText(someUnavailable ? Messages.get(UNAVAILABLE_NOTICE) : "");
        countLabel.setText(Messages.count("count.customers", customers.size()));
        clearSearchLink.setVisible(searching);
        clearSearchLink.setManaged(searching);
    }

    private void selectCustomer(long id) {
        customerTable.getItems().stream().filter(c -> c.id() == id).findFirst().ifPresent(c -> {
            customerTable.getSelectionModel().select(c);
            customerTable.scrollTo(c);
        });
    }

    private void configureColumns() {
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        nameColumn.setCellFactory(column -> TableCells.optionalText());
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().phone()));
        phoneColumn.setCellFactory(column -> encryptedValueCell());
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().email()));
        emailColumn.setCellFactory(column -> TableCells.optionalText());
        addressColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().address()));
        addressColumn.setCellFactory(column -> encryptedValueCell());
    }

    /** Phone and address: the decrypted value, a dash if there is none, or "Unavailable" if it could not be decrypted. */
    private static TableCell<Customer, String> encryptedValueCell() {
        return TableCells.optionalText(
                customer -> customer.sensitiveDataUnavailable() ? Messages.get(UNAVAILABLE) : TableCells.DASH);
    }

    private Window owner() {
        Scene scene = customerTable.getScene();
        return scene == null ? null : scene.getWindow();
    }

    /** The real dialogs: customer form, delete confirmation and error alert. */
    private final class WindowDialogs implements Dialogs {
        @Override
        public Optional<Customer> editCustomer(Customer customer) {
            return new CustomerFormDialog(owner(), customerService, customer).showAndWait();
        }

        @Override
        public boolean confirmDelete(Customer customer) {
            return Alerts.confirmDelete(owner(), Messages.get("customers.delete.question"),
                    Messages.get("list.deleteWarning", customer.name()));
        }

        @Override
        public void showError(String message) {
            Alerts.error(owner(), message);
        }
    }
}
