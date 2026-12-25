package kg.ecla.techmarket.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

import kg.ecla.techmarket.controller.LoginController;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthService;

/** Swaps the root of the single application scene between login, registration and the main shell. */
public final class Navigator {

    private static final String FXML_BASE = "/kg/ecla/techmarket/fxml/";
    private static final String STYLESHEET = "/kg/ecla/techmarket/css/app.css";
    private static Scene scene;

    private Navigator() {
    }

    /** URL of the application stylesheet. Dialogs have their own scene, so they add it explicitly. */
    public static String stylesheet() {
        return Objects.requireNonNull(Navigator.class.getResource(STYLESHEET), "app.css not found").toExternalForm();
    }

    public static void init(Scene appScene) {
        scene = appScene;
    }

    /** First run (no users) goes to registration, otherwise to login. */
    public static void showStart() {
        if (AppContext.auth().hasUsers()) {
            showLogin(null);
        } else {
            showRegister();
        }
    }

    public static LoginController showLogin(String notice) {
        FXMLLoader loader = loader("login.fxml");
        scene.setRoot(load(loader));
        LoginController controller = loader.getController();
        controller.setNotice(notice);
        return controller;
    }

    /**
     * Registration exists only for the first run. Once an account exists, this shows the login screen with
     * a message instead, whatever called it.
     */
    public static void showRegister() {
        if (AppContext.auth().hasUsers()) {
            showLogin(null).showError(AuthService.REGISTRATION_CLOSED);
            return;
        }
        scene.setRoot(load(loader("register.fxml")));
    }

    public static void showMain() {
        scene.setRoot(load(loader("main.fxml")));
    }

    public static FXMLLoader loader(String fxmlName) {
        URL url = Objects.requireNonNull(Navigator.class.getResource(FXML_BASE + fxmlName),
                fxmlName + " not found");
        return new FXMLLoader(url);
    }

    public static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + loader.getLocation(), e);
        }
    }
}
