package kg.ecla.techmarket.controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthException;
import kg.ecla.techmarket.service.AuthService;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Navigator;

/** Sign-in screen with the 30-second lockout countdown. */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Label noticeLabel;
    @FXML private Button loginButton;

    private final AuthService auth = AppContext.auth();
    private Timeline countdown;

    @FXML
    private void initialize() {
        bindVisibility(errorLabel);
        bindVisibility(noticeLabel);
        resumeLockIfActive();
    }

    public void setNotice(String notice) {
        noticeLabel.setText(notice == null ? "" : notice);
    }

    @FXML
    private void onLogin() {
        errorLabel.setText("");
        String username = usernameField.getText();
        char[] password = passwordField.getText().toCharArray();
        if (username.isBlank() || password.length == 0) {
            errorLabel.setText("Enter your username and password");
            return;
        }
        loginButton.setDisable(true);
        loginButton.setText("Signing in…");
        Async.run(() -> auth.login(username, password), user -> Navigator.showMain(), this::onLoginFailed);
    }

    private void onLoginFailed(Throwable error) {
        loginButton.setText("Sign in");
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
            errorLabel.setText("Unexpected error. Please try again.");
        }
    }

    @FXML
    private void onRegister() {
        Navigator.showRegister();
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
        errorLabel.setText("Too many failed attempts. Try again in "
                + auth.lockout().remainingSeconds() + " seconds");
    }

    private static void bindVisibility(Label label) {
        label.visibleProperty().bind(label.textProperty().isNotEmpty());
        label.managedProperty().bind(label.visibleProperty());
    }
}
