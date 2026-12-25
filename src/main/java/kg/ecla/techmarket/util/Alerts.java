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
        return dangerConfirmation(owner, title, message, DELETE, FormDialog.CANCEL);
    }

    /** @return true only if the user clicked the action button, for example "Cancel order" */
    public static boolean confirmAction(Window owner, String title, String message, String actionText, String keepText) {
        return actionConfirmation(owner, title, message, actionText, keepText).showAndWait()
                .filter(button -> button.getButtonData() == ButtonData.OK_DONE)
                .isPresent();
    }

    /**
     * Like {@link #deleteConfirmation} for another action that cannot be undone: the action button is red and
     * the other one ({@code keepText}, for example "Keep order") is the default.
     */
    public static Alert actionConfirmation(Window owner, String title, String message, String actionText, String keepText) {
        return dangerConfirmation(owner, title, message, new ButtonType(actionText, ButtonData.OK_DONE),
                new ButtonType(keepText, ButtonData.CANCEL_CLOSE));
    }

    private static Alert dangerConfirmation(Window owner, String title, String message, ButtonType action, ButtonType keep) {
        Alert alert = styled(new Alert(Alert.AlertType.CONFIRMATION, message, action, keep), owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        Button actionButton = (Button) alert.getDialogPane().lookupButton(action);
        actionButton.setDefaultButton(false);
        actionButton.getStyleClass().add("danger-button");
        Button keepButton = (Button) alert.getDialogPane().lookupButton(keep);
        keepButton.setDefaultButton(true);
        keepButton.getStyleClass().add("neutral-button"); // default, but not styled as the main action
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
