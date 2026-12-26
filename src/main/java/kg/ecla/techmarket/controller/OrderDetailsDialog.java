package kg.ecla.techmarket.controller;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;

import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** Modal, read-only window with the details of one order and a "Close" button. */
public final class OrderDetailsDialog {

    public static final ButtonType CLOSE = new ButtonType("button.close", ButtonData.CANCEL_CLOSE);

    private final Dialog<Void> dialog = new Dialog<>();

    public OrderDetailsDialog(Window owner, OrderDetails details) {
        FXMLLoader loader = Navigator.loader("order-details.fxml");
        Parent content = Navigator.load(loader);
        OrderDetailsController view = loader.getController();
        view.show(details);
        dialog.setTitle(Messages.get("order.details.title", details.order().number()));
        if (owner != null) {
            dialog.initOwner(owner);
        }
        DialogPane pane = dialog.getDialogPane();
        Navigator.applyTheme(pane);
        pane.getStyleClass().add("form-dialog");
        pane.setContent(content);
        FormDialog.setButtons(pane, CLOSE);
    }

    public void showAndWait() {
        dialog.showAndWait();
    }

    Dialog<Void> dialog() {
        return dialog;
    }
}
