package kg.ecla.techmarket.util;

import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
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
        Alert alert = styled(new Alert(Alert.AlertType.CONFIRMATION, message, action, keep), owner);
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
        Alert alert = styled(new Alert(Alert.AlertType.ERROR, message,
                new ButtonType(Messages.get("button.ok"), ButtonData.OK_DONE)), owner);
        alert.setTitle("TechMarket");
        setHeader(alert, Messages.get("error.actionFailed"), Icon.Symbol.ERROR);
        alert.showAndWait();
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

    private static Alert styled(Alert alert, Window owner) {
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.setGraphic(null);
        Navigator.applyTheme(alert.getDialogPane());
        return alert;
    }
}
