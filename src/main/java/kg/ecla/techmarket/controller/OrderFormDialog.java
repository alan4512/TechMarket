package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.OrderService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/**
 * Modal "New order" dialog. "Create order" saves the order through {@link OrderService#create}; if the service
 * refuses it, the dialog stays open with the messages. The result is the saved order.
 */
public final class OrderFormDialog {

    public static final ButtonType CREATE = new ButtonType("button.createOrder", ButtonData.OK_DONE);

    private final Dialog<Order> dialog;
    private final OrderFormController form;

    public OrderFormDialog(Window owner, OrderService orders, CustomerService customers, ProductService products) {
        FXMLLoader loader = Navigator.loader("order-form.fxml");
        Parent content = Navigator.load(loader);
        form = loader.getController();
        form.init(orders, customers, products);
        dialog = FormDialog.create(owner, Messages.get("order.new"), content, CREATE,
                () -> orders.create(form.customerId(), form.items()), form::showErrors);
    }

    public Optional<Order> showAndWait() {
        return dialog.showAndWait();
    }

    Dialog<Order> dialog() {
        return dialog;
    }
}
