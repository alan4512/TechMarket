package kg.ecla.techmarket.util;

import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

/** Styled confirmation and error alerts. */
public final class Alerts {

    private Alerts() {
    }

    /** @return true only if the user clicked "Delete" */
    public static boolean confirmDelete(Window owner, String title, String message) {
        return isConfirmed(deleteConfirmation(owner, title, message));
    }

    /**
     * A delete confirmation in which Cancel is the default button,
     * so pressing Enter by accident does not delete anything.
     */
    public static Alert deleteConfirmation(Window owner, String title, String message) {
        return actionConfirmation(owner, title, message, Messages.get("button.delete"), Messages.get("button.cancel"));
    }

    /** @return true only if the user clicked the action button, for example "Cancel order" */
    public static boolean confirmAction(Window owner, String title, String message, String actionText, String keepText) {
        return isConfirmed(actionConfirmation(owner, title, message, actionText, keepText));
    }

    private static boolean isConfirmed(Alert question) {
        return question.showAndWait().filter(button -> button.getButtonData() == ButtonData.OK_DONE).isPresent();
    }

    /**
     * Like {@link #deleteConfirmation} for another action that cannot be undone: the action button is red and
     * the other one ({@code keepText}, for example "Keep order") is the default.
     */
    public static Alert actionConfirmation(Window owner, String title, String message, String actionText, String keepText) {
        ButtonType action = new ButtonType(actionText, ButtonData.OK_DONE);
        ButtonType keep = new ButtonType(keepText, ButtonData.CANCEL_CLOSE);
        Alert alert = alert(Alert.AlertType.CONFIRMATION, owner, message, action, keep);
        alert.setTitle(title);
        setHeader(alert, title, Icon.Symbol.WARNING);
        Button actionButton = (Button) alert.getDialogPane().lookupButton(action);
        actionButton.setDefaultButton(false);
        actionButton.getStyleClass().add("danger-button");
        Button keepButton = (Button) alert.getDialogPane().lookupButton(keep);
        keepButton.setDefaultButton(true);
        keepButton.getStyleClass().add("neutral-button"); // default, but not styled as the main action
        return alert;
    }

    public static void error(Window owner, String message) {
        errorMessage(owner, message).showAndWait();
    }

    public static Alert errorMessage(Window owner, String message) {
        Alert alert = alert(Alert.AlertType.ERROR, owner, message,
                new ButtonType(Messages.get("button.ok"), ButtonData.OK_DONE));
        alert.setTitle("TechMarket");
        setHeader(alert, Messages.get("error.actionFailed"), Icon.Symbol.ERROR);
        return alert;
    }

    /** The heading with an icon before it; JavaFX itself would put the icon at the other end. */
    private static void setHeader(Alert alert, String text, Icon.Symbol symbol) {
        alert.setHeaderText(text);
        StackPane tile = new StackPane(new Icon(symbol));
        tile.getStyleClass().addAll("icon-tile", "icon-tile-danger");
        Label heading = new Label(text);
        heading.getStyleClass().add("alert-title");
        heading.setWrapText(true);
        HBox header = new HBox(14, tile, heading);
        header.getStyleClass().add("alert-header");
        header.setAlignment(Pos.CENTER_LEFT);
        alert.getDialogPane().setHeader(header);
    }

    private static Alert alert(Alert.AlertType type, Window owner, String message, ButtonType... buttons) {
        Alert alert = new Alert(type);
        if (owner != null) {
            alert.initOwner(owner);
        }
        DialogPane pane = new MessagePane();
        pane.setContentText(message);
        pane.getButtonTypes().setAll(buttons);
        alert.setDialogPane(pane);
        Navigator.applyTheme(pane);
        return alert;
    }

    /**
     * Its height depends on its width, because the message wraps. JavaFX's own pane does not say so; its window
     * opens with room for one line and is not always corrected: at a scale of 150 % Chinese messages were cut off.
     */
    private static final class MessagePane extends DialogPane {
        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }
    }
}
