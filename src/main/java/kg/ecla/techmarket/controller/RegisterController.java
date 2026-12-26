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
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.LanguageBox;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** First-run screen that creates the administrator account. Closed once any account exists. */
public class RegisterController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmField;
    @FXML private Label errorLabel;
    @FXML private Button registerButton;
    @FXML private Hyperlink backLink;
    @FXML private LanguageBox languageBox;

    private final AuthService auth = AppContext.auth();

    @FXML
    private void initialize() {
        errorLabel.visibleProperty().bind(errorLabel.textProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        languageBox.onChosen(this::changeLanguage);
        if (auth.hasUsers()) {
            // The app never shows this screen once an account exists (no link, and Navigator refuses);
            // this covers anything that loads the screen directly.
            closeRegistration();
        } else {
            backLink.setVisible(false);
            backLink.setManaged(false);
        }
    }

    /** Shows the screen again in the other language, with what the user has typed. */
    private void changeLanguage(Language language) {
        boolean saved = AppContext.languages().choose(language);
        Navigator.showRegister().ifPresent(next -> {
            next.usernameField.setText(usernameField.getText());
            next.passwordField.setText(passwordField.getText());
            next.confirmField.setText(confirmField.getText());
            next.languageBox.requestFocus();
            if (!saved) {
                next.errorLabel.setText(Messages.get("language.notSaved"));
            }
        });
    }

    /** Disables the form, explains why, and offers the way back to sign in. */
    private void closeRegistration() {
        errorLabel.setText(Messages.get(AuthService.REGISTRATION_CLOSED));
        usernameField.setDisable(true);
        passwordField.setDisable(true);
        confirmField.setDisable(true);
        registerButton.setDisable(true);
        registerButton.setText(Messages.get("register.button"));
        backLink.setVisible(true);
        backLink.setManaged(true);
    }

    @FXML
    private void onRegister() {
        errorLabel.setText("");
        String username = usernameField.getText();
        char[] password = passwordField.getText().toCharArray();
        char[] confirm = confirmField.getText().toCharArray();
        registerButton.setDisable(true);
        registerButton.setText(Messages.get("register.busy"));
        languageBox.setDisable(true);
        Async.run(() -> {
            auth.register(username, password, confirm);
            return username.trim();
        }, name -> Navigator.showLogin(() -> Messages.get("register.done", name)), this::onFailed);
    }

    private void onFailed(Throwable error) {
        languageBox.setDisable(false);
        if (error instanceof AuthService.RegistrationClosedException) {
            // For example, another window of the app created the administrator account a moment earlier.
            closeRegistration();
            return;
        }
        registerButton.setDisable(false);
        registerButton.setText(Messages.get("register.button"));
        errorLabel.setText(error instanceof AuthException
                ? error.getMessage() : Messages.get("app.unexpectedError"));
    }

    @FXML
    private void onBack() {
        Navigator.showLogin(null);
    }
}
