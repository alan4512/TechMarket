package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** Modal "Add customer" / "Edit customer" dialog. The result is the saved customer. */
public final class CustomerFormDialog {

    private final Dialog<Customer> dialog;
    private final CustomerFormController form;

    /** @param existing the customer to edit, or null to add a new one */
    public CustomerFormDialog(Window owner, CustomerService customers, Customer existing) {
        FXMLLoader loader = Navigator.loader("customer-form.fxml");
        Parent content = Navigator.load(loader);
        form = loader.getController();
        if (existing != null) {
            form.edit(existing);
        }
        Long id = existing == null ? null : existing.id();
        dialog = FormDialog.create(owner,
                Messages.get(existing == null ? "customer.add" : "customer.edit"), content,
                () -> customers.save(id, form.input()), form::showErrors);
    }

    public Optional<Customer> showAndWait() {
        return dialog.showAndWait();
    }

    Dialog<Customer> dialog() {
        return dialog;
    }
}
