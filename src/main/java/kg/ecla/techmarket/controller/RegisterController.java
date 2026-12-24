package kg.ecla.techmarket.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthException;
import kg.ecla.techmarket.service.AuthService;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Navigator;

/** Registration screen (also the first-run screen when no account exists yet). */
public class RegisterController {

    @FXML private Label headingLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmField;
    @FXML private Label errorLabel;
    @FXML private Button registerButton;
    @FXML private Hyperlink backLink;

    private final AuthService auth = AppContext.auth();

    @FXML
    private void initialize() {
        errorLabel.visibleProperty().bind(errorLabel.textProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        boolean firstRun = !auth.hasUsers();
        headingLabel.setText(firstRun ? "Create the administrator account" : "Create an account");
        backLink.setVisible(!firstRun);
        backLink.setManaged(!firstRun);
    }

    @FXML
    private void onRegister() {
        errorLabel.setText("");
        String username = usernameField.getText();
        char[] password = passwordField.getText().toCharArray();
        char[] confirm = confirmField.getText().toCharArray();
        registerButton.setDisable(true);
        registerButton.setText("Creating account…");
        Async.run(() -> {
            auth.register(username, password, confirm);
            return username.trim();
        }, name -> Navigator.showLogin("Account created. Sign in as \"" + name + "\"."), this::onFailed);
    }

    private void onFailed(Throwable error) {
        registerButton.setDisable(false);
        registerButton.setText("Create account");
        errorLabel.setText(error instanceof AuthException
                ? error.getMessage() : "Unexpected error. Please try again.");
    }

    @FXML
    private void onBack() {
        Navigator.showLogin(null);
    }
}
