package kg.ecla.techmarket.util;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javafx.beans.value.ObservableValue;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;

import kg.ecla.techmarket.service.ValidationException;

/**
 * Shows validation messages next to form fields and marks the fields red.
 * A field's message disappears as soon as the user changes that field.
 */
public final class FieldErrors {

    private static final String INVALID = "invalid";

    private final Label formError;
    private final Map<String, Control> controls = new LinkedHashMap<>();
    private final Map<String, Label> messages = new HashMap<>();

    /** @param formError label for messages that do not belong to one field */
    public FieldErrors(Label formError) {
        this.formError = formError;
        Flash.hideWhenEmpty(formError);
    }

    public FieldErrors add(String key, Control control, Label message) {
        controls.put(key, control);
        messages.put(key, message);
        Flash.hideWhenEmpty(message);
        ObservableValue<?> value = valueOf(control);
        if (value != null) {
            value.addListener((obs, old, now) -> clear(key));
        }
        return this;
    }

    public void show(ValidationException e) {
        clearAll();
        if (e.fieldErrors().isEmpty()) {
            formError.setText(e.getMessage());
            return;
        }
        e.fieldErrors().forEach((key, text) -> {
            Label message = messages.get(key);
            if (message == null) {
                formError.setText(text);
            } else {
                message.setText(text);
                markInvalid(controls.get(key));
            }
        });
        controls.values().stream()
                .filter(c -> c.getStyleClass().contains(INVALID))
                .findFirst()
                .ifPresent(Control::requestFocus);
    }

    public void clearAll() {
        formError.setText("");
        controls.keySet().forEach(this::clear);
    }

    /** Removes the message of one field, for a field whose changes are not noticed by itself (such as a table). */
    public void clear(String key) {
        messages.get(key).setText("");
        controls.get(key).getStyleClass().remove(INVALID);
    }

    private static void markInvalid(Control control) {
        if (!control.getStyleClass().contains(INVALID)) {
            control.getStyleClass().add(INVALID);
        }
    }

    private static ObservableValue<?> valueOf(Control control) {
        if (control instanceof TextInputControl text) {
            return text.textProperty();
        }
        if (control instanceof ComboBoxBase<?> combo) {
            return combo.valueProperty();
        }
        return null;
    }
}
