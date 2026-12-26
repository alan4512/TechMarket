package kg.ecla.techmarket.controller;

import java.util.function.Supplier;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthException;
import kg.ecla.techmarket.service.AuthService;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.LanguageBox;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** Sign-in screen with the 30-second lockout countdown. */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Label noticeLabel;
    @FXML private Label accountsWarning;
    @FXML private HBox registerPrompt;
    @FXML private Button loginButton;
    @FXML private LanguageBox languageBox;

    private final AuthService auth = AppContext.auth();
    private Timeline countdown;
    private Supplier<String> notice;

    @FXML
    private void initialize() {
        bindVisibility(errorLabel);
        bindVisibility(noticeLabel);
        bindVisibility(accountsWarning);
        int accounts = auth.accountCount();
        // Registration is only for the first run: once the administrator account exists, there is no link to it.
        registerPrompt.setVisible(accounts == 0);
        registerPrompt.setManaged(accounts == 0);
        accountsWarning.setText(accounts > 1 ? multipleAccountsWarning(accounts) : "");
        languageBox.onChosen(this::changeLanguage);
        resumeLockIfActive();
    }

    /** Shows the screen again in the other language, with what the user has typed. */
    private void changeLanguage(Language language) {
        boolean saved = AppContext.languages().choose(language);
        if (countdown != null) {
            countdown.stop(); // the new screen has its own
        }
        LoginController next = Navigator.showLogin(notice);
        next.usernameField.setText(usernameField.getText());
        next.passwordField.setText(passwordField.getText());
        next.languageBox.requestFocus();
        if (!saved) {
            next.showError(Messages.get("language.notSaved"));
        }
    }

    /** Shown when a database from before the one-account rule still has several accounts (none is deleted). */
    static String multipleAccountsWarning(int accounts) {
        return Messages.get("login.severalAccounts", accounts);
    }

    public void setNotice(Supplier<String> notice) {
        this.notice = notice;
        noticeLabel.setText(notice == null ? "" : notice.get());
    }

    /** Shows an error above the Sign in button, for example after something tried to open registration. */
    public void showError(String message) {
        errorLabel.setText(message == null ? "" : message);
    }

    @FXML
    private void onLogin() {
        errorLabel.setText("");
        String username = usernameField.getText();
        char[] password = passwordField.getText().toCharArray();
        if (username.isBlank() || password.length == 0) {
            errorLabel.setText(Messages.get("login.empty"));
            return;
        }
        loginButton.setDisable(true);
        loginButton.setText(Messages.get("login.busy"));
        languageBox.setDisable(true);
        Async.run(() -> auth.login(username, password), user -> Navigator.showMain(), this::onLoginFailed);
    }

    private void onLoginFailed(Throwable error) {
        loginButton.setText(Messages.get("login.button"));
        languageBox.setDisable(false);
        passwordField.clear();
        if (error instanceof AuthException e) {
            if (e.lockedSeconds() > 0) {
                startCountdown();
            } else {
                loginButton.setDisable(false);
                errorLabel.setText(e.getMessage());
            }
        } else {
            loginButton.setDisable(false);
            errorLabel.setText(Messages.get("app.unexpectedError"));
        }
    }

    @FXML
    private void onRegister() {
        Navigator.showRegister(); // refuses, and returns here with a message, once an account exists
    }

    private void resumeLockIfActive() {
        if (auth.lockout().isLocked()) {
            startCountdown();
        }
    }

    /** Disables the form and shows the remaining seconds until the lock expires. */
    private void startCountdown() {
        loginButton.setDisable(true);
        updateCountdownText();
        if (countdown != null) {
            countdown.stop();
        }
        countdown = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (auth.lockout().isLocked()) {
                updateCountdownText();
            } else {
                countdown.stop();
                errorLabel.setText("");
                loginButton.setDisable(false);
            }
        }));
        countdown.setCycleCount(Timeline.INDEFINITE);
        countdown.play();
    }

    private void updateCountdownText() {
        errorLabel.setText(Messages.get("auth.locked", auth.lockout().remainingSeconds()));
    }

    private static void bindVisibility(Label label) {
        label.visibleProperty().bind(label.textProperty().isNotEmpty());
        label.managedProperty().bind(label.visibleProperty());
    }
}
