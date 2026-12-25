package kg.ecla.techmarket.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.service.CustomerService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.FieldErrors;
import kg.ecla.techmarket.util.Flash;

/** Customer form (name, phone, email, address) shown inside {@link CustomerFormDialog}. */
public class CustomerFormController {

    static final String UNAVAILABLE_NOTICE = "This customer's phone and address cannot be shown: they were "
            + "encrypted by another account or changed outside TechMarket. Enter them again to replace them.";

    @FXML private Label titleLabel;
    @FXML private Label formError;
    @FXML private Label unavailableNotice;
    @FXML private TextField nameField;
    @FXML private Label nameError;
    @FXML private TextField phoneField;
    @FXML private Label phoneError;
    @FXML private TextField emailField;
    @FXML private Label emailError;
    @FXML private TextArea addressField;
    @FXML private Label addressError;

    private FieldErrors errors;

    @FXML
    private void initialize() {
        errors = new FieldErrors(formError)
                .add(CustomerService.NAME, nameField, nameError)
                .add(CustomerService.PHONE, phoneField, phoneError)
                .add(CustomerService.EMAIL, emailField, emailError)
                .add(CustomerService.ADDRESS, addressField, addressError);
        Flash.hideWhenEmpty(unavailableNotice);
        Platform.runLater(nameField::requestFocus);
    }

    /** Turns the form into "Edit customer" with the fields filled from {@code existing} (already decrypted). */
    void edit(Customer existing) {
        titleLabel.setText("Edit customer");
        nameField.setText(existing.name());
        phoneField.setText(orEmpty(existing.phone()));
        emailField.setText(orEmpty(existing.email()));
        addressField.setText(orEmpty(existing.address()));
        unavailableNotice.setText(existing.sensitiveDataUnavailable() ? UNAVAILABLE_NOTICE : "");
        errors.clearAll();
    }

    CustomerInput input() {
        return new CustomerInput(nameField.getText(), phoneField.getText(), emailField.getText(), addressField.getText());
    }

    void showErrors(ValidationException e) {
        errors.show(e);
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }
}
