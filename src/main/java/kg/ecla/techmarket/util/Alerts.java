package kg.ecla.techmarket.util;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Styled confirmation and error alerts. */
public final class Alerts {

    private static final ButtonType DELETE = new ButtonType("Delete", ButtonData.OK_DONE);
    private static final ButtonType OK = new ButtonType("OK", ButtonData.OK_DONE);

    private Alerts() {
    }

    /** @return true only if the user clicked "Delete" */
    public static boolean confirmDelete(Window owner, String title, String message) {
        return deleteConfirmation(owner, title, message).showAndWait().filter(DELETE::equals).isPresent();
    }

    /**
     * A delete confirmation in which Cancel is the default button,
     * so pressing Enter by accident does not delete anything.
     */
    public static Alert deleteConfirmation(Window owner, String title, String message) {
        Alert alert = styled(new Alert(Alert.AlertType.CONFIRMATION, message, DELETE, FormDialog.CANCEL), owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        Button delete = (Button) alert.getDialogPane().lookupButton(DELETE);
        delete.setDefaultButton(false);
        delete.getStyleClass().add("danger-button");
        Button cancel = (Button) alert.getDialogPane().lookupButton(FormDialog.CANCEL);
        cancel.setDefaultButton(true);
        cancel.getStyleClass().add("neutral-button"); // default, but not styled as the main action
        return alert;
    }

    public static void error(Window owner, String message) {
        Alert alert = styled(new Alert(Alert.AlertType.ERROR, message, OK), owner);
        alert.setTitle("TechMarket");
        alert.setHeaderText("This action could not be completed");
        alert.showAndWait();
    }

    private static Alert styled(Alert alert, Window owner) {
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.setGraphic(null);
        alert.getDialogPane().getStylesheets().add(Navigator.stylesheet());
        return alert;
    }
}
