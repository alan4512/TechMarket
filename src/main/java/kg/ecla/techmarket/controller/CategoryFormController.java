package kg.ecla.techmarket.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.FieldErrors;

/** Category form (name and optional description) shown inside {@link CategoryFormDialog}. */
public class CategoryFormController {

    @FXML private Label formError;
    @FXML private TextField nameField;
    @FXML private Label nameError;
    @FXML private TextArea descriptionField;
    @FXML private Label descriptionError;

    private FieldErrors errors;

    @FXML
    private void initialize() {
        errors = new FieldErrors(formError)
                .add(CategoryService.NAME, nameField, nameError)
                .add(CategoryService.DESCRIPTION, descriptionField, descriptionError);
        Platform.runLater(nameField::requestFocus);
    }

    String name() {
        return nameField.getText();
    }

    String description() {
        return descriptionField.getText();
    }

    void showErrors(ValidationException e) {
        errors.show(e);
    }
}
