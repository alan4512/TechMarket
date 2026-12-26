package kg.ecla.techmarket.util;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;

import kg.ecla.techmarket.service.ValidationException;

/**
 * Builds Save/Cancel dialogs around an FXML form.
 * Saving happens inside the dialog: if validation fails the click is consumed, the dialog stays open
 * and the user keeps everything they typed.
 */
public final class FormDialog {

    /** The text is a key of {@link Messages}; {@link #setButtons} shows it in the language of the app. */
    public static final ButtonType SAVE = new ButtonType("button.save", ButtonData.OK_DONE);
    public static final ButtonType CANCEL = new ButtonType("button.cancel", ButtonData.CANCEL_CLOSE);

    @FunctionalInterface
    public interface SaveAction<T> {
        T save() throws ValidationException;
    }

    private FormDialog() {
    }

    /** @return a dialog whose result is the saved object, or empty if the user cancelled */
    public static <T> Dialog<T> create(Window owner, String title, Parent form,
                                       SaveAction<T> saveAction, Consumer<ValidationException> showErrors) {
        return create(owner, title, form, SAVE, saveAction, showErrors);
    }

    /** The same with another save button, for example "Create order". */
    public static <T> Dialog<T> create(Window owner, String title, Parent form, ButtonType saveButtonType,
                                       SaveAction<T> saveAction, Consumer<ValidationException> showErrors) {
        Dialog<T> dialog = new Dialog<>();
        dialog.setTitle(title);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        DialogPane pane = dialog.getDialogPane();
        Navigator.applyTheme(pane);
        pane.getStyleClass().add("form-dialog");
        pane.setContent(form);
        setButtons(pane, saveButtonType, CANCEL);

        AtomicReference<T> saved = new AtomicReference<>();
        Button saveButton = (Button) pane.lookupButton(saveButtonType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                saved.set(saveAction.save());
            } catch (ValidationException e) {
                showErrors.accept(e);
                growToFitContent(pane);
                event.consume();
            } catch (RuntimeException e) {
                showErrors.accept(new ValidationException(Messages.get("error.notSaved", e.getMessage())));
                growToFitContent(pane);
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == saveButtonType ? saved.get() : null);
        return dialog;
    }

    /**
     * Gives a dialog its buttons. The text of each type is a key of {@link Messages}: the types are constants,
     * while the text must follow the language of the app (that of JavaFX's own types follows Windows).
     */
    public static void setButtons(DialogPane pane, ButtonType... types) {
        pane.getButtonTypes().setAll(types);
        for (ButtonType type : types) {
            ((Button) pane.lookupButton(type)).setText(Messages.get(type.getText()));
        }
    }

    /** Error messages make the form taller; resize the window so the Save/Cancel buttons stay visible. */
    private static void growToFitContent(DialogPane pane) {
        Window window = pane.getScene() == null ? null : pane.getScene().getWindow();
        if (window != null && window.isShowing()) {
            Platform.runLater(window::sizeToScene);
        }
    }
}
